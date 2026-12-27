import { Badge, type Tone } from './ui'

const MAP: Record<string, { label: string; tone: Tone }> = {
  SCHEDULED: { label: 'По расписанию', tone: 'info' },
  CANCELLED: { label: 'Отменён', tone: 'bad' },
  DEPARTED: { label: 'В пути', tone: 'warn' },
  COMPLETED: { label: 'Завершён', tone: 'neutral' },
}

export const TRIP_STATUSES = Object.entries(MAP).map(([code, v]) => [code, v.label] as const)

export function TripBadge({ status }: { status: string }) {
  const m = MAP[status] ?? { label: status, tone: 'neutral' as Tone }
  return <Badge tone={m.tone}>{m.label}</Badge>
}
