import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { api, qs } from '../api'
import { isoDay, money, STATUS_LABELS } from '../format'
import RevenueChart from '../RevenueChart'
import type { Stats } from '../types'
import { Card, ErrorBox, Loading, Stat } from '../ui'

const ORDER = ['CONFIRMED', 'RESERVED', 'PENDING', 'REFUND_PENDING', 'REFUNDED', 'CANCELLED', 'REJECTED']

export default function DashboardPage() {
  const [from, setFrom] = useState(isoDay(-29))
  const [to, setTo] = useState(isoDay(0))

  const { data, error, isLoading } = useQuery({
    queryKey: ['stats', from, to],
    queryFn: () => api<Stats>('GET', `/api/order/orders/stats${qs({ from, to })}`),
    refetchInterval: 10_000,
  })

  const total = data?.ordersTotal ?? 0

  return (
    <>
      <div className="page-head">
        <h2>Дашборд</h2>
        <div className="filters">
          <label>
            с
            <input type="date" value={from} max={to} onChange={(e) => setFrom(e.target.value)} />
          </label>
          <label>
            по
            <input type="date" value={to} min={from} onChange={(e) => setTo(e.target.value)} />
          </label>
        </div>
      </div>

      <ErrorBox error={error} />
      {isLoading && <Loading />}

      {data && (
        <>
          <div className="stats">
            <Stat label="Заказов" value={data.ordersTotal} />
            <Stat label="Выручка (после возвратов)" value={money(data.revenue)} />
            <Stat label="Продано билетов" value={data.ticketsSold} hint="по оплаченным заказам" />
            <Stat
              label="Возвраты в процессе"
              value={data.byStatus['REFUND_PENDING'] ?? 0}
              hint="ждут платёжный сервис"
            />
          </div>

          <div className="grid2">
            <Card title="Выручка по дням">
              <RevenueChart data={data.revenueByDay} />
            </Card>

            <Card title="Заказы по статусам">
              <div className="bars">
                {ORDER.map((s) => {
                  const n = data.byStatus[s] ?? 0
                  const pct = total ? (n / total) * 100 : 0
                  return (
                    <div className="bar-row" key={s}>
                      <span className="bar-label">{STATUS_LABELS[s] ?? s}</span>
                      <div className="bar-track">
                        <div className={`bar-fill s-${s}`} style={{ width: `${pct}%` }} />
                      </div>
                      <span className="bar-n">{n}</span>
                    </div>
                  )
                })}
              </div>
            </Card>
          </div>

          <Card title="Топ маршрутов по выручке">
            {data.topRoutes.length === 0 ? (
              <div className="muted">Пока нет оплаченных заказов</div>
            ) : (
              <table>
                <thead>
                  <tr>
                    <th>Маршрут</th>
                    <th className="num">Заказов</th>
                    <th className="num">Выручка</th>
                  </tr>
                </thead>
                <tbody>
                  {data.topRoutes.map((r) => (
                    <tr key={`${r.from}-${r.to}`}>
                      <td>
                        {r.from} → {r.to}
                      </td>
                      <td className="num">{r.orders}</td>
                      <td className="num">{money(r.revenue)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </Card>
        </>
      )}
    </>
  )
}
