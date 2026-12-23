#!/usr/bin/env bash
# Вспомогательные функции разработки.
# Подключение: source infra/dev.sh

# --- пути и инфраструктура ---
DEV_SCRIPT="${BASH_SOURCE[0]}"

if [[ "$DEV_SCRIPT" != /* ]]; then
  DEV_SCRIPT="$PWD/$DEV_SCRIPT"
fi

DEV_SCRIPT="$(realpath "$DEV_SCRIPT")"
RAILWAY_HOME="$(cd "$(dirname "$DEV_SCRIPT")/.." && pwd)"

INFRA_FILE="$RAILWAY_HOME/infra/docker-compose.infra.yml"
DC="docker compose -f $INFRA_FILE"

PSQLC="$DC exec -T postgres psql -U railway -d catalog"
PSQLI="$DC exec -T postgres psql -U railway -d inventory"
PSQLO="$DC exec -T postgres psql -U railway -d orders"
PSQLP="$DC exec -T postgres psql -U railway -d passengers"
PSQLPAY="$DC exec -T postgres psql -U railway -d payments"

MQ="http://localhost:15672/api"

if [[ ! -f "$INFRA_FILE" ]]; then
  echo "Ошибка: не найден файл $INFRA_FILE" >&2
  return 1 2>/dev/null || exit 1
fi
# Проверка, что скрипт подключён из правильного проекта.
if [[ ! -f "$INFRA_FILE" ]]; then
  echo "Ошибка: не найден файл $INFRA_FILE" >&2
  return 1 2>/dev/null || exit 1
fi

# --- даты ---
day() {
  # day       = сегодня по Минску
  # day 1     = завтра
  # day -1    = вчера
  TZ=Europe/Minsk date -d "${1:-0} days" +%F
}

now_utc() {
  date -u +%Y-%m-%dT%H:%M:%SZ
}

# --- токены и HTTP-запросы ---
kc_token() {
  # kc_token [логин] [пароль]
  local login="${1:-admin}"
  local password="${2:-admin}"
  local response token

  response=$(curl -fsS \
    -X POST "http://localhost:8180/realms/railway/protocol/openid-connect/token" \
    -d grant_type=password \
    -d client_id=dev-cli \
    --data-urlencode "username=$login" \
    --data-urlencode "password=$password") || {
    echo "Ошибка: Keycloak недоступен или отклонил запрос" >&2
    return 1
  }

  token=$(jq -er '.access_token' <<<"$response") || {
    echo "Ошибка: Keycloak не вернул access_token" >&2
    return 1
  }

  printf '%s\n' "$token"
}

code() {
  # code URL [аргументы curl...]
  curl -sS -o /dev/null -w '%{http_code}\n' "$@"
}

gw() {
  # gw МЕТОД /api/путь [JSON]
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local token

  token=$(kc_token) || return 1

  local args=(
    -sS
    -w '%{stderr}[HTTP %{http_code}]\n'
    -X "$method"
    "http://localhost:8080$path"
    -H "Authorization: Bearer $token"
    -H 'Content-Type: application/json'
  )

  if [[ $# -ge 3 ]]; then
    args+=(--data "$body")
  fi

  curl "${args[@]}"
}

pa() {
  # pa ЛОГИН ПАРОЛЬ МЕТОД ПУТЬ [JSON]
  local login="$1"
  local password="$2"
  local method="$3"
  local path="$4"
  local body="${5:-}"
  local token

  token=$(kc_token "$login" "$password") || return 1

  local args=(
    -sS
    -w '%{stderr}[HTTP %{http_code}]\n'
    -X "$method"
    "http://localhost:8087$path"
    -H "Authorization: Bearer $token"
    -H 'Content-Type: application/json'
  )

  if [[ $# -ge 5 ]]; then
    args+=(--data "$body")
  fi

  curl "${args[@]}"
}

payd() {
  # payd МЕТОД ПУТЬ [JSON]
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local token

  token=$(kc_token) || return 1

  local args=(
    -sS
    -w '%{stderr}[HTTP %{http_code}]\n'
    -X "$method"
    "http://localhost:8085$path"
    -H "Authorization: Bearer $token"
    -H 'Content-Type: application/json'
  )

  if [[ $# -ge 3 ]]; then
    args+=(--data "$body")
  fi

  curl "${args[@]}"
}

# --- RabbitMQ ---
mq_debug_init() {
  # Создаёт durable debug-очередь и подписывает её на все события.
  local response

  response=$(curl -fsS -u guest:guest \
    -X PUT "$MQ/queues/%2F/debug" \
    -H 'content-type: application/json' \
    -d '{"durable":true}') || return 1

  response=$(curl -fsS -u guest:guest \
    -X POST "$MQ/bindings/%2F/e/railway.events/q/debug" \
    -H 'content-type: application/json' \
    -d '{"routing_key":"#"}') || return 1

  echo "Debug-очередь создана и привязана к railway.events (#)."
}

mq_publish() {
  # mq_publish КЛЮЧ 'ТЕЛО-СТРОКОЙ'
  local key="$1"
  local body="$2"

  jq -n \
    --arg key "$key" \
    --arg body "$body" \
    '{
      properties: {
        content_type: "application/json",
        delivery_mode: 2
      },
      routing_key: $key,
      payload: $body,
      payload_encoding: "string"
    }' |
    curl -fsS -u guest:guest \
      -X POST "$MQ/exchanges/%2F/railway.events/publish" \
      -H 'content-type: application/json' \
      -d @- |
    jq -c .
}

ev() {
  # ev КЛЮЧ 'PAYLOAD-JSON'
  # MSGID можно задать заранее для повторной публикации с тем же ID.
  local key="$1"
  local payload="$2"
  local message_id="${MSGID:-$(cat /proc/sys/kernel/random/uuid)}"
  local timestamp
  local body

  timestamp=$(now_utc) || return 1

  body=$(jq -nc \
    --arg id "$message_id" \
    --arg type "$key" \
    --arg at "$timestamp" \
    --argjson payload "$payload" \
    '{
      messageId: $id,
      type: $type,
      occurredAt: $at,
      payload: $payload
    }') || return 1

  mq_publish "$key" "$body"
}

mq_peek() {
  # mq_peek [КОЛИЧЕСТВО]
  # Читает сообщения из debug с requeue: сообщения остаются в очереди.
  local count="${1:-20}"

  if ! [[ "$count" =~ ^[1-9][0-9]*$ ]]; then
    echo "Ошибка: количество должно быть положительным числом" >&2
    return 2
  fi

  curl -fsS -u guest:guest \
    -X POST "$MQ/queues/%2F/debug/get" \
    -H 'content-type: application/json' \
    -d "$(jq -nc --argjson count "$count" '{
      count: $count,
      ackmode: "ack_requeue_true",
      encoding: "auto"
    }')" |
    jq -c '
      if type == "array" then
        .[] |
        (.payload |
          if type == "string" then (fromjson? // .) else . end
        ) as $body |
        {
          key: .routing_key,
          payload: ($body.payload // $body)
        }
      else
        .
      end
    '
}

mq_purge() {
  # Удаляет ВСЕ сообщения из debug-очереди.
  curl -fsS -u guest:guest \
    -X DELETE "$MQ/queues/%2F/debug/contents"
  echo "Очередь debug очищена."
}

mq_count() {
  # mq_count [ИМЯ_ОЧЕРЕДИ]
  local queue="${1:-debug}"

  curl -fsS -u guest:guest \
    "$MQ/queues/%2F/$queue" |
    jq '.messages'
}

# --- заказы ---
tk() {
  # tk ВАГОН МЕСТО ПАССАЖИР
  jq -nc \
    --argjson carriage "$1" \
    --argjson seat "$2" \
    --arg traveler "$3" \
    '{
      carriageNumber: $carriage,
      seatNumber: $seat,
      travelerId: $traveler
    }'
}

mkorder() {
  # mkorder ОТ ДО '[билеты]'
  # Используются переменные ACC и TRIP.
  if [[ -z "${ACC:-}" || -z "${TRIP:-}" ]]; then
    echo "Ошибка: сначала выполни setup_ctx" >&2
    return 1
  fi

  local tickets="$3"

  if ! jq -e 'type == "array" and length > 0' <<<"$tickets" >/dev/null; then
    echo "Ошибка: третий аргумент должен быть непустым JSON-массивом билетов" >&2
    return 1
  fi

  local body
  body=$(jq -nc \
    --arg account "$ACC" \
    --argjson trip "$TRIP" \
    --arg from "$1" \
    --arg to "$2" \
    --argjson tickets "$tickets" \
    '{
      accountId: $account,
      tripId: $trip,
      fromStation: $from,
      toStation: $to,
      tickets: $tickets
    }') || return 1

  gw POST /api/order/orders "$body"
}

ost() {
  # ost UUID_ЗАКАЗА
  gw GET "/api/order/orders/$1" 2>/dev/null | jq -er '.status'
}

wait_status() {
  # wait_status ЗАКАЗ СТАТУС [СЕКУНД]
  local order="$1"
  local expected="$2"
  local timeout="${3:-30}"
  local t0 t1 status=""

  t0=$(date +%s.%N)

  for ((i = 0; i < timeout * 5; i++)); do
    status=$(ost "$order" 2>/dev/null) || status=""

    if [[ "$status" == "$expected" ]]; then
      break
    fi

    sleep 0.2
  done

  t1=$(date +%s.%N)

  awk \
    -v a="$t0" \
    -v b="$t1" \
    -v s="${status:-UNKNOWN}" \
    -v e="$expected" \
    'BEGIN {
      printf "статус %s, ожидался %s, прошло %.1f с\n", s, e, b-a
      if (s != e) exit 1
    }'
}

# --- тестовые данные ---
mktr() {
  # mktr ИМЯ ДОКУМЕНТ
  # Создаёт тестового пассажира для пользователя user.
  local first_name="$1"
  local document="$2"
  local body

  body=$(jq -nc \
    --arg first "$first_name" \
    --arg document "$document" \
    '{
      lastName: "Тестов",
      firstName: $first,
      middleName: "Тестович",
      birthDate: "1985-01-01",
      phone: "+375291230000",
      documentType: "PASSPORT_RB",
      documentNumber: $document
    }') || return 1

  pa user user POST /me/travelers "$body" |
    jq -er '.id'
}

setup_ctx() {
  # setup_ctx [ДНЕЙ_ВПЕРЁД]
  # Выбирает рейс Минск-Брест и подготавливает тестовых пассажиров.
  local d="${1:-2}"
  local route_response trip_response traveler_response
  local route_id trip_date id i
  local names=(Алексей Борис Виктор Георгий Денис Егор)

  if ! [[ "$d" =~ ^-?[0-9]+$ ]]; then
    echo "Ошибка: количество дней должно быть целым числом" >&2
    return 2
  fi

  trip_date=$(day "$d") || return 1

  route_response=$(gw GET /api/catalog/routes 2>/dev/null) || return 1

  route_id=$(jq -er '
    [.[] | select(.code == "MIN-BRS-1") | .id] | first
  ' <<<"$route_response") || {
    echo "Ошибка: маршрут MIN-BRS-1 не найден" >&2
    return 1
  }

  trip_response=$(gw GET \
    "/api/catalog/trips?routeId=$route_id&from=$trip_date&to=$trip_date" \
    2>/dev/null) || return 1

  TRIP=$(jq -er '.content[0].id // empty' <<<"$trip_response") || {
    echo "Ошибка: на $trip_date нет доступных рейсов Минск-Брест" >&2
    return 1
  }

  ACC=$(pa user user GET /me 2>/dev/null | jq -er '.id') || {
    echo "Ошибка: не удалось получить учётную запись пользователя user" >&2
    return 1
  }

  traveler_response=$(pa user user GET /me/travelers 2>/dev/null) || return 1

  T_SELF=$(jq -r '[.[] | select(.self == true) | .id] | first // empty' <<<"$traveler_response")
  T_WIFE=$(jq -r '[.[] | select(.firstName == "Мария") | .id] | first // empty' <<<"$traveler_response")
  T_KID=$(jq -r '[.[] | select(.firstName == "Анна") | .id] | first // empty' <<<"$traveler_response")

  P=()

  for i in 1 2 3 4 5 6; do
    id=$(jq -r \
      --arg document "TS000000$i" \
      '[.[] | select(.documentNumber == $document) | .id] | first // empty' \
      <<<"$traveler_response")

    if [[ -z "$id" ]]; then
      id=$(mktr "${names[$((i - 1))]}" "TS000000$i") || {
        echo "Ошибка: не удалось создать тестового пассажира TS000000$i" >&2
        return 1
      }
    fi

    P+=("$id")
  done

  echo "Рейс: $TRIP ($trip_date)"
  echo "Учётная запись: $ACC"
  echo "Я: ${T_SELF:-не найден}"
  echo "Жена: ${T_WIFE:-не найдена}"
  echo "Дочь: ${T_KID:-не найдена}"
  echo "Тестовых пассажиров: ${#P[@]}"
}
