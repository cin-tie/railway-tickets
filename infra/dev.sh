#!/usr/bin/env bash
# Вспомогательные функции разработки Railway Tickets.
#
# Подключение:
#   source infra/dev.sh
#
# Работает из любой директории.
# Корень проекта определяется относительно расположения этого файла.

# ============================================================
# 1. Пути и конфигурация
# ============================================================

# Определяем абсолютный путь к корню проекта.
# Можно переопределить через RAILWAY_HOME до подключения скрипта.
# Корень проекта: из RAILWAY_HOME, если там верный путь, иначе по расположению этого файла.
# readlink вместо cd: у некоторых оболочек cd печатает путь в stdout и портит значение.
if [[ -z "${RAILWAY_HOME:-}" || ! -f "$RAILWAY_HOME/infra/docker-compose.infra.yml" ]]; then
  RAILWAY_HOME="$(dirname "$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")")"
fi

INFRA_COMPOSE="$RAILWAY_HOME/infra/docker-compose.infra.yml"

# Проверяем расположение инфраструктуры.
if [[ ! -f "$INFRA_COMPOSE" ]]; then
  echo "Ошибка: не найден файл $INFRA_COMPOSE" >&2
  return 1 2>/dev/null || exit 1
fi

# Docker Compose.
# Используем массив, чтобы корректно обрабатывать пути.
DC=(docker compose -f "$INFRA_COMPOSE")

# Подключения к базам PostgreSQL.
PSQLC=("${DC[@]}" exec -T postgres psql -U railway -d catalog)
PSQLI=("${DC[@]}" exec -T postgres psql -U railway -d inventory)
PSQLO=("${DC[@]}" exec -T postgres psql -U railway -d orders)
PSQLP=("${DC[@]}" exec -T postgres psql -U railway -d passengers)
PSQLPAY=("${DC[@]}" exec -T postgres psql -U railway -d payments)

# Адреса сервисов.
KC_URL="${KC_URL:-http://localhost:8180}"
GW_URL="${GW_URL:-http://localhost:8080}"
PA_URL="${PA_URL:-http://localhost:8087}"
PAY_URL="${PAY_URL:-http://localhost:8085}"

# RabbitMQ Management API.
MQ="${MQ:-http://localhost:15672/api}"
MQ_USER="${MQ_USER:-guest}"
MQ_PASSWORD="${MQ_PASSWORD:-guest}"

# ============================================================
# 2. Общие вспомогательные функции
# ============================================================

# Выполняет docker compose с конфигурацией проекта.
dc() {
  "${DC[@]}" "$@"
}

# Проверка наличия необходимых утилит.
_require_commands() {
  local command

  for command in "$@"; do
    if ! command -v "$command" >/dev/null 2>&1; then
      echo "Ошибка: не найдена команда $command" >&2
      return 1
    fi
  done
}

# Проверка обязательных переменных.
_require_vars() {
  local name

  for name in "$@"; do
    if [[ -z "${!name:-}" || "${!name}" == "null" ]]; then
      echo "Ошибка: переменная $name не задана. Сначала выполни setup_ctx." >&2
      return 1
    fi
  done
}

# UUID.
_uuid() {
  if command -v uuidgen >/dev/null 2>&1; then
    uuidgen | tr '[:upper:]' '[:lower:]'
  else
    cat /proc/sys/kernel/random/uuid
  fi
}

# ============================================================
# 3. PostgreSQL
# ============================================================

# Примеры:
#   "${PSQLC[@]}" -c "SELECT * FROM station;"
#   "${PSQLI[@]}" -c "\dt"
#   "${PSQLO[@]}" -c "SELECT * FROM orders;"

# ============================================================
# 4. Дата и время
# ============================================================

# day [количество дней от сегодня]
# day       -> сегодня
# day 1     -> завтра
# day -1    -> вчера

day() {
  TZ=Europe/Minsk date -d "+${1:-0} days" +%F
}

# ============================================================
# 5. Keycloak
# ============================================================

# kc_token [логин] [пароль]
#
# По умолчанию:
#   kc_token       -> admin/admin
#   kc_token user user -> обычный пользователь

kc_token() {
  local username="${1:-admin}"
  local password="${2:-admin}"
  local response
  local token

  response=$(curl -fsS -X POST \
    "$KC_URL/realms/railway/protocol/openid-connect/token" \
    -H 'Content-Type: application/x-www-form-urlencoded' \
    --data-urlencode 'grant_type=password' \
    --data-urlencode 'client_id=dev-cli' \
    --data-urlencode "username=$username" \
    --data-urlencode "password=$password") || {
    echo "Ошибка: Keycloak недоступен или отклонил запрос." >&2
    return 1
  }

  token=$(jq -er '.access_token // empty' <<<"$response") || {
    echo "Ошибка получения токена Keycloak:" >&2
    jq -r '.error_description // .error // .' <<<"$response" >&2
    return 1
  }

  printf '%s\n' "$token"
}

# ============================================================
# 6. HTTP-запросы
# ============================================================

# HTTP-код ответа.
#
# Пример:
#   code http://localhost:8080/actuator/health

code() {
  curl -sS -o /dev/null -w '%{http_code}\n' "$@"
}

# ------------------------------------------------------------
# Gateway
# ------------------------------------------------------------

# gw МЕТОД /api/путь [JSON]
#
# Примеры:
#   gw GET /api/catalog/stations
#   gw POST /api/order/orders '{"example":true}'

gw() {
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local token

  token=$(kc_token) || return 1

  local args=(
    -sS
    -w '%{stderr}[HTTP %{http_code}]\n'
    -X "$method"
    "$GW_URL$path"
    -H "Authorization: Bearer $token"
    -H 'Content-Type: application/json'
  )

  if [[ -n "$body" ]]; then
    args+=(--data-binary "$body")
  fi

  curl "${args[@]}"
}

# ------------------------------------------------------------
# Passenger Service
# ------------------------------------------------------------

# pa ЛОГИН ПАРОЛЬ МЕТОД ПУТЬ [JSON]
#
# Примеры:
#   pa user user GET /me
#   pa user user GET /me/travelers

pa() {
  local username="$1"
  local password="$2"
  local method="$3"
  local path="$4"
  local body="${5:-}"
  local token

  token=$(kc_token "$username" "$password") || return 1

  local args=(
    -sS
    -w '%{stderr}[HTTP %{http_code}]\n'
    -X "$method"
    "$PA_URL$path"
    -H "Authorization: Bearer $token"
    -H 'Content-Type: application/json'
  )

  if [[ -n "$body" ]]; then
    args+=(--data-binary "$body")
  fi

  curl "${args[@]}"
}

# ------------------------------------------------------------
# Payment Service
# ------------------------------------------------------------

# payd МЕТОД ПУТЬ [JSON]

payd() {
  local method="$1"
  local path="$2"
  local body="${3:-}"
  local token

  token=$(kc_token) || return 1

  local args=(
    -sS
    -w '%{stderr}[HTTP %{http_code}]\n'
    -X "$method"
    "$PAY_URL$path"
    -H "Authorization: Bearer $token"
    -H 'Content-Type: application/json'
  )

  if [[ -n "$body" ]]; then
    args+=(--data-binary "$body")
  fi

  curl "${args[@]}"
}

# ============================================================
# 7. RabbitMQ
# ============================================================

# ------------------------------------------------------------
# Создание debug-очереди
# ------------------------------------------------------------

mq_debug_init() {
  # Создаёт очередь debug и привязывает её ко всем событиям.

  curl -fsS -u "$MQ_USER:$MQ_PASSWORD" -X PUT \
    "$MQ/queues/%2F/debug" \
    -H 'content-type: application/json' \
    -d '{"durable":true}' >/dev/null || return 1

  curl -fsS -u "$MQ_USER:$MQ_PASSWORD" -X POST \
    "$MQ/bindings/%2F/e/railway.events/q/debug" \
    -H 'content-type: application/json' \
    -d '{"routing_key":"#"}' >/dev/null || return 1

  echo "Debug-очередь создана и привязана к railway.events."
}

# ------------------------------------------------------------
# Публикация сообщения
# ------------------------------------------------------------

# mq_publish ROUTING_KEY 'ТЕЛО-СОБЫТИЯ'

mq_publish() {
  local routing_key="$1"
  local body="$2"

  jq -n \
    --arg key "$routing_key" \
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
    curl -fsS -u "$MQ_USER:$MQ_PASSWORD" \
      -X POST "$MQ/exchanges/%2F/railway.events/publish" \
      -H 'content-type: application/json' \
      -d @- |
    jq -c .
}

# ------------------------------------------------------------
# Генерация и отправка события
# ------------------------------------------------------------

# ev ROUTING_KEY 'PAYLOAD-JSON'
#
# Можно заранее задать MSGID:
# MSGID=123456 ev order.created '{"orderId":1}'

ev() {
  local routing_key="$1"
  local payload="$2"
  local message_id="${MSGID:-$(_uuid)}"
  local occurred_at
  local event

  occurred_at=$(date -u +'%Y-%m-%dT%H:%M:%SZ')

  if ! jq -e . >/dev/null 2>&1 <<<"$payload"; then
    echo "Ошибка: payload должен быть корректным JSON." >&2
    return 1
  fi

  event=$(jq -nc \
    --arg id "$message_id" \
    --arg type "$routing_key" \
    --arg time "$occurred_at" \
    --argjson payload "$payload" \
    '{
            messageId: $id,
            type: $type,
            occurredAt: $time,
            payload: $payload
        }') || return 1

  mq_publish "$routing_key" "$event"
}

# ------------------------------------------------------------
# Просмотр сообщений без удаления
# ------------------------------------------------------------

# mq_peek [КОЛИЧЕСТВО]

mq_peek() {
  local count="${1:-20}"

  curl -fsS -u "$MQ_USER:$MQ_PASSWORD" \
    -X POST "$MQ/queues/%2F/debug/get" \
    -H 'content-type: application/json' \
    -d "$(jq -nc --argjson count "$count" '{
            count: $count,
            ackmode: "ack_requeue_true",
            encoding: "auto"
        }')" |
    jq -c '
            if type == "array" then
                .[] | {
                    key: .routing_key,
                    payload: (
                        .payload
                        | if type == "string"
                          then (try fromjson catch .)
                          else .
                          end
                    )
                }
            else
                .
            end
        '
}

# ------------------------------------------------------------
# Очистка debug-очереди
# ------------------------------------------------------------

mq_purge() {
  curl -fsS -u "$MQ_USER:$MQ_PASSWORD" \
    -X DELETE "$MQ/queues/%2F/debug/contents"
  echo
}

# ------------------------------------------------------------
# Количество сообщений
# ------------------------------------------------------------

# mq_count [ИМЯ_ОЧЕРЕДИ]

mq_count() {
  curl -fsS -u "$MQ_USER:$MQ_PASSWORD" \
    "$MQ/queues/%2F/${1:-debug}" |
    jq -r '.messages // 0'
}

# ============================================================
# 8. Работа с заказами
# ============================================================

# ------------------------------------------------------------
# Создание JSON билета
# ------------------------------------------------------------

# tk ВАГОН МЕСТО ID_ПАССАЖИРА

tk() {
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

# ------------------------------------------------------------
# Создание заказа
# ------------------------------------------------------------

# mkorder ОТ ДО '[билеты]'

mkorder() {
  _require_vars ACC TRIP || return 1

  gw POST /api/order/orders \
    "$(jq -nc \
      --arg account "$ACC" \
      --argjson trip "$TRIP" \
      --arg from "$1" \
      --arg to "$2" \
      --argjson tickets "$3" \
      '{
                accountId: $account,
                tripId: $trip,
                fromStation: $from,
                toStation: $to,
                tickets: $tickets
            }')"
}

# ------------------------------------------------------------
# Получение статуса заказа
# ------------------------------------------------------------

# ost ID_ЗАКАЗА

ost() {
  gw GET "/api/order/orders/$1" 2>/dev/null |
    jq -r '.status // "UNKNOWN"'
}

# ------------------------------------------------------------
# Ожидание статуса заказа
# ------------------------------------------------------------

# wait_status ЗАКАЗ ОЖИДАЕМЫЙ_СТАТУС [ТАЙМАУТ_СЕК]

wait_status() {
  local order_id="$1"
  local expected="$2"
  local timeout="${3:-30}"
  local start
  local status="UNKNOWN"

  start=$(date +%s)

  while (($(date +%s) - start < timeout)); do
    status=$(ost "$order_id")

    if [[ "$status" == "$expected" ]]; then
      printf 'Успех: статус %s достигнут за %s с.\n' \
        "$status" "$(($(date +%s) - start))"
      return 0
    fi

    sleep 0.2
  done

  printf 'Таймаут: ожидался %s, текущий статус %s.\n' \
    "$expected" "$status"

  return 1
}

# ============================================================
# 9. Тестовые пассажиры
# ============================================================

# ------------------------------------------------------------
# Создание пассажира
# ------------------------------------------------------------

# mktr ИМЯ НОМЕР_ДОКУМЕНТА

mktr() {
  local first_name="$1"
  local document_number="$2"
  local response

  response=$(pa user user POST /me/travelers \
    "$(jq -nc \
      --arg first "$first_name" \
      --arg document "$document_number" \
      '{
                lastName: "Тестов",
                firstName: $first,
                middleName: "Тестович",
                birthDate: "1985-01-01",
                phone: "+375291230000",
                documentType: "PASSPORT_RB",
                documentNumber: $document
            }')") || return 1

  jq -er '.id // empty' <<<"$response" || {
    echo "Не удалось создать пассажира. Ответ сервиса:" >&2
    jq . <<<"$response" >&2 2>/dev/null || echo "$response" >&2
    return 1
  }
}

# ============================================================
# 10. Подготовка контекста тестирования
# ============================================================

# setup_ctx [ДНЕЙ_ВПЕРЁД]
#
# Подготавливает:
#   ACC     - ID учётной записи
#   TRIP    - ID рейса Минск-Брест
#   T_SELF  - ID текущего пользователя
#   T_WIFE  - ID Марии
#   T_KID   - ID Анны
#   P       - массив из шести тестовых пассажиров

setup_ctx() {
  local days="${1:-2}"
  local route_id
  local trips
  local travelers
  local i
  local id

  local names=(
    Алексей
    Борис
    Виктор
    Георгий
    Денис
    Егор
  )

  echo "Получаю маршрут MIN-BRS-1..."

  route_id=$(
    gw GET /api/catalog/routes 2>/dev/null |
      jq -er '.[] | select(.code == "MIN-BRS-1") | .id' |
      head -n 1
  ) || {
    echo "Ошибка: маршрут MIN-BRS-1 не найден." >&2
    return 1
  }

  echo "Ищу рейс на $(day "$days")..."

  trips=$(gw GET \
    "/api/catalog/trips?routeId=$route_id&from=$(day "$days")&to=$(day "$days")" \
    2>/dev/null) || return 1

  TRIP=$(jq -er '.content[0].id // empty' <<<"$trips") || {
    echo "Ошибка: на $(day "$days") не найден рейс MIN-BRS-1." >&2
    return 1
  }

  echo "Получаю учётную запись и пассажиров..."

  ACC=$(pa user user GET /me 2>/dev/null |
    jq -er '.id // empty') || {
    echo "Ошибка: не удалось получить учётную запись user." >&2
    return 1
  }

  travelers=$(pa user user GET /me/travelers 2>/dev/null) || return 1

  T_SELF=$(jq -r \
    '.[] | select(.self == true) | .id' \
    <<<"$travelers" | head -n 1)

  T_WIFE=$(jq -r \
    '.[] | select(.firstName == "Мария") | .id' \
    <<<"$travelers" | head -n 1)

  T_KID=$(jq -r \
    '.[] | select(.firstName == "Анна") | .id' \
    <<<"$travelers" | head -n 1)

  # Создаём шесть тестовых пассажиров,
  # если они ещё не существуют.

  P=()

  for i in 1 2 3 4 5 6; do

    id=$(jq -r \
      --arg document "TS000000$i" \
      '.[] | select(.documentNumber == $document) | .id' \
      <<<"$travelers" | head -n 1)

    if [[ -z "$id" || "$id" == "null" ]]; then

      id=$(mktr "${names[$((i - 1))]}" "TS000000$i") || {
        echo "Ошибка создания тестового пассажира TS000000$i." >&2
        return 1
      }

      # Обновляем список после создания пассажира.
      travelers=$(pa user user GET /me/travelers 2>/dev/null) || return 1
    fi

    P+=("$id")
  done

  echo
  echo "Контекст подготовлен:"
  echo "  Проект:     $RAILWAY_HOME"
  echo "  Рейс:       $TRIP ($(day "$days"))"
  echo "  Учётка:     $ACC"
  echo "  Я:          ${T_SELF:-не найден}"
  echo "  Жена:       ${T_WIFE:-не найдена}"
  echo "  Дочь:       ${T_KID:-не найдена}"
  echo "  Тестовых:   ${#P[@]}"
}

# ============================================================
# 11. Проверка окружения
# ============================================================

_require_commands curl jq date docker || return 1

echo "Railway Tickets dev.sh загружен."
echo "Корень проекта: $RAILWAY_HOME"
echo "Инфраструктура: $INFRA_COMPOSE"
echo

# ============================================================
# 12. Совместимость с пошаговыми инструкциями
# ============================================================

# В инструкциях базы вызываются как $PSQLI -c "...", поэтому здесь это строки, а не массивы.
# (Работает, пока в пути проекта нет пробелов.)
unset PSQLC PSQLI PSQLO PSQLP PSQLPAY
_dcs="${DC[*]}"
PSQLC="$_dcs exec -T postgres psql -U railway -d catalog"
PSQLI="$_dcs exec -T postgres psql -U railway -d inventory"
PSQLO="$_dcs exec -T postgres psql -U railway -d orders"
PSQLP="$_dcs exec -T postgres psql -U railway -d passengers"
PSQLPAY="$_dcs exec -T postgres psql -U railway -d payments"
PSQLN="$_dcs exec -T postgres psql -U railway -d notifications"

uuid() { _uuid; }

# --- Mailpit ---
MAILPIT="${MAILPIT:-http://localhost:8025/api/v1}"
mail_clear() { curl -s -X DELETE "$MAILPIT/messages" -o /dev/null -w "очистка Mailpit: %{http_code}\n"; }
mail_count() { curl -s "$MAILPIT/messages" | jq .total; }
mail_list()  { curl -s "$MAILPIT/messages?limit=${1:-10}" | jq -r '.messages[] | "\(.Created[0:19])  \(.To[0].Address)  \(.Subject)"'; }
mail_last()  { curl -s "$MAILPIT/message/latest" | jq -r '"От:   \(.From.Address)\nКому: \(.To[0].Address)\nТема: \(.Subject)\n\n\(.Text)"'; }
mail_ids()   { curl -s -G "$MAILPIT/search" --data-urlencode "query=to:$1" | jq -r '.messages[].ID'; }
mail_to()    { curl -s -G "$MAILPIT/search" --data-urlencode "query=to:$1" | jq '.messages | length'; }

wait_notif() {   # wait_notif ЗАКАЗ ВИД СТАТУС [секунд]
  local s
  for _ in $(seq 1 $(( ${4:-30} * 2 ))); do
    s=$($PSQLN -t -A -c "SELECT status FROM notification WHERE order_id='$1' AND kind='$2';")
    [ "$s" = "$3" ] && break; sleep 0.5
  done
  echo "письмо $2: ${s:-нет}"
}

# синтетическое событие order.confirmed: fake_confirmed ЗАКАЗ EMAIL
fake_confirmed() {
  ev order.confirmed "$(jq -nc --arg o "$1" --arg e "$2" '{orderId:$o,accountId:"11111111-1111-1111-1111-111111111111",email:$e,
    trainNumber:"701",fromStation:"Минск-Пассажирский",toStation:"Барановичи-Центральные",
    departureAt:"2027-01-10T03:00:00Z",totalAmount:21.75,currency:"BYN",
    tickets:[{ticketNumber:"BY27010100000001",carriage:5,seat:12,carriageType:"COUPE",passenger:"Тестов Тест Тестович",price:14.50},
             {ticketNumber:"BY27010100000002",carriage:5,seat:13,carriageType:"COUPE",passenger:"Тестова Анна Тестовна",price:7.25}]}')"
}
