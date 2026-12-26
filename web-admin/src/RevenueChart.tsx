import { money } from './format'

interface Props {
  data: { day: string; orders: number; revenue: number }[]
}

/** Столбчатая диаграмма выручки по дням на чистом SVG: без библиотек графиков. */
export default function RevenueChart({ data }: Props) {
  if (data.length === 0) {
    return <div className="muted">Нет данных за выбранный период</div>
  }
  const w = 640
  const h = 220
  const pad = { l: 48, r: 8, t: 12, b: 28 }
  const max = Math.max(...data.map((d) => d.revenue), 1)
  const innerH = h - pad.t - pad.b
  const bw = (w - pad.l - pad.r) / data.length
  const step = Math.ceil(data.length / 10)

  return (
    <svg viewBox={`0 0 ${w} ${h}`} className="chart" role="img" aria-label="Выручка по дням">
      {[0, 0.5, 1].map((t) => {
        const y = pad.t + innerH * (1 - t)
        return (
          <g key={t}>
            <line x1={pad.l} x2={w - pad.r} y1={y} y2={y} className="grid" />
            <text x={pad.l - 6} y={y + 4} textAnchor="end" className="axis">
              {Math.round(max * t)}
            </text>
          </g>
        )
      })}
      {data.map((d, i) => {
        const bh = innerH * (d.revenue / max)
        const x = pad.l + i * bw + bw * 0.15
        return (
          <g key={d.day}>
            <rect x={x} y={pad.t + innerH - bh} width={bw * 0.7} height={Math.max(bh, 1)} rx={3} className="bar">
              <title>{`${d.day}: ${money(d.revenue)}, заказов: ${d.orders}`}</title>
            </rect>
            {i % step === 0 && (
              <text x={x + (bw * 0.7) / 2} y={h - 8} textAnchor="middle" className="axis">
                {d.day.slice(5)}
              </text>
            )}
          </g>
        )
      })}
    </svg>
  )
}
