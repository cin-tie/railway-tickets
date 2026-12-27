const TZ = 'Europe/Minsk'

export function money(value: number | null | undefined, currency = 'BYN'): string {
  if (value === null || value === undefined) return '—'
  const n = value.toLocaleString('ru-RU', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
  return `${n} ${currency}`
}

/** Время всегда по Минску, независимо от пояса компьютера. */
export function dateTime(iso: string | null | undefined): string {
  if (!iso) return '—'
  return new Date(iso).toLocaleString('ru-RU', {
    timeZone: TZ,
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

/** Дата YYYY-MM-DD по Минску со сдвигом в днях от сегодня. */
export function isoDay(offsetDays = 0): string {
  return new Date(Date.now() + offsetDays * 86_400_000).toLocaleDateString('sv-SE', { timeZone: TZ })
}

export const shortId = (id: string): string => id.slice(0, 8)

export const STATUS_LABELS: Record<string, string> = {
  PENDING: 'В обработке',
  RESERVED: 'Места удержаны',
  CONFIRMED: 'Оплачен',
  CANCELLED: 'Отменён',
  REJECTED: 'Отклонён',
  REFUND_PENDING: 'Возврат в процессе',
  REFUNDED: 'Возвращён',
  PARTIALLY_REFUNDED: 'Возвращён частично',
  COMPLETED: 'Оплачен',
  FAILED: 'Ошибка',
  ISSUED: 'Выпущен',
  SENT: 'Отправлено',
}

export const REASON_LABELS: Record<string, string> = {
  PAYMENT_FAILED: 'платёж не прошёл',
  EXPIRED: 'истекло время на оплату',
  TIMEOUT: 'нет ответа от сервиса мест',
  BY_ADMIN: 'отменён администратором',
  BY_ADMIN_FORCED: 'принудительный возврат',
  TRIP_CANCELLED: 'рейс отменён',
  SEATS_TAKEN: 'места заняты',
  TRIP_CLOSED: 'рейс закрыт для продаж',
}

export const CARRIAGE_LABELS: Record<string, string> = {
  SEAT: 'сидячий',
  PLATZKART: 'плацкарт',
  COUPE: 'купе',
  LUX: 'СВ',
}

export const DOCUMENT_LABELS: Record<string, string> = {
  PASSPORT_RB: 'Паспорт РБ',
  ID_CARD_RB: 'ID-карта РБ',
  FOREIGN_PASSPORT: 'Загранпаспорт',
  BIRTH_CERTIFICATE: 'Свидетельство о рождении',
}

export const CATEGORY_LABELS: Record<string, string> = { ADULT: 'взрослый', CHILD: 'детский' }

export const NOTIFICATION_LABELS: Record<string, string> = {
  ORDER_CONFIRMED: 'Подтверждение заказа',
  ORDER_CANCELLED: 'Отмена заказа',
  ORDER_REFUNDED: 'Возврат',
}

export const TRAIN_KIND_LABELS: Record<string, string> = {
  FAST: 'Скорый',
  PASSENGER: 'Пассажирский',
  HIGH_SPEED: 'Скоростной',
}

/** Порядок и названия дней недели: значения совпадают с java.time.DayOfWeek. */
export const DAYS: [string, string][] = [
  ['MONDAY', 'Пн'],
  ['TUESDAY', 'Вт'],
  ['WEDNESDAY', 'Ср'],
  ['THURSDAY', 'Чт'],
  ['FRIDAY', 'Пт'],
  ['SATURDAY', 'Сб'],
  ['SUNDAY', 'Вс'],
]

/** 230 -> «3 ч 50 мин». */
export function offsetText(min: number | null | undefined): string {
  if (min === null || min === undefined || Number.isNaN(min)) return '—'
  return `${Math.floor(min / 60)} ч ${String(min % 60).padStart(2, '0')} мин`
}

/** Тариф за километр: от двух до четырёх знаков. */
export function rate(value: number): string {
  return value.toLocaleString('ru-RU', { minimumFractionDigits: 2, maximumFractionDigits: 4 })
}
