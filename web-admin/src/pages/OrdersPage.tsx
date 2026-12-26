import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { api, qs } from '../api'
import { dateTime, money, shortId, STATUS_LABELS } from '../format'
import type { Order, Page } from '../types'
import { Card, ErrorBox, Loading, StatusBadge } from '../ui'

const STATUSES = ['PENDING', 'RESERVED', 'CONFIRMED', 'CANCELLED', 'REJECTED', 'REFUND_PENDING', 'REFUNDED']

export default function OrdersPage() {
  const navigate = useNavigate()
  const [status, setStatus] = useState('')
  const [accountId, setAccountId] = useState('')
  const [tripId, setTripId] = useState('')
  const [page, setPage] = useState(0)

  const { data, error, isLoading, isFetching } = useQuery({
    queryKey: ['orders', status, accountId, tripId, page],
    queryFn: () =>
      api<Page<Order>>(
        'GET',
        `/api/order/orders${qs({ status, accountId: accountId.trim(), tripId: tripId.trim(), page, size: 15 })}`,
      ),
    refetchInterval: 5_000,
    placeholderData: keepPreviousData,
  })

  return (
    <>
      <div className="page-head">
        <h2>Заказы {isFetching && <span className="muted small-text">обновление…</span>}</h2>
        <div className="filters">
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value)
              setPage(0)
            }}
          >
            <option value="">Все статусы</option>
            {STATUSES.map((s) => (
              <option key={s} value={s}>
                {STATUS_LABELS[s]}
              </option>
            ))}
          </select>
          <input
            placeholder="ID учётной записи"
            value={accountId}
            onChange={(e) => {
              setAccountId(e.target.value)
              setPage(0)
            }}
          />
          <input
            placeholder="ID рейса"
            className="short"
            value={tripId}
            onChange={(e) => {
              setTripId(e.target.value)
              setPage(0)
            }}
          />
        </div>
      </div>

      <ErrorBox error={error} />
      {isLoading && <Loading />}

      {data && (
        <Card>
          {data.content.length === 0 ? (
            <div className="muted">Заказов не найдено</div>
          ) : (
            <table className="clickable">
              <thead>
                <tr>
                  <th>Заказ</th>
                  <th>Создан</th>
                  <th>Маршрут</th>
                  <th>Отправление</th>
                  <th className="num">Билетов</th>
                  <th className="num">Сумма</th>
                  <th>Статус</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((o) => (
                  <tr key={o.id} onClick={() => navigate(`/orders/${o.id}`)}>
                    <td>
                      <code>{shortId(o.id)}</code>
                    </td>
                    <td>{dateTime(o.createdAt)}</td>
                    <td>
                      {o.from.name} → {o.to.name}
                      <div className="muted small-text">поезд {o.trainNumber}</div>
                    </td>
                    <td>{dateTime(o.departureAt)}</td>
                    <td className="num">{o.tickets.length}</td>
                    <td className="num">{money(o.totalAmount, o.currency)}</td>
                    <td>
                      <StatusBadge status={o.status} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <div className="pager">
            <button className="btn small" disabled={page === 0} onClick={() => setPage(page - 1)}>
              ← Назад
            </button>
            <span className="muted">
              Страница {data.page + 1} из {Math.max(data.totalPages, 1)} · всего {data.totalElements}
            </span>
            <button className="btn small" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>
              Вперёд →
            </button>
          </div>
        </Card>
      )}
    </>
  )
}
