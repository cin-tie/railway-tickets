import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, qs } from '../api'
import { CARRIAGE_LABELS, dateTime, money, shortId } from '../format'
import FormModal from '../FormModal'
import { TripBadge } from '../tripUi'
import type { Availability, Order, Page, TripDetail } from '../types'
import { Card, ErrorBox, Loading, StatusBadge } from '../ui'

export default function TripDetailPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [cancelling, setCancelling] = useState(false)

  const detail = useQuery({
    queryKey: ['trip', id],
    queryFn: () => api<TripDetail>('GET', `/api/catalog/trips/${id}`),
  })
  const stopsCount = detail.data?.stops.length ?? 0

  // места живут в inventory: рейс мог быть ему ещё не известен, тогда блок просто скрывается
  const avail = useQuery({
    queryKey: ['trip-avail', id, stopsCount],
    enabled: stopsCount >= 2,
    retry: false,
    refetchInterval: 10_000,
    queryFn: () => api<Availability>('GET', `/api/inventory/trips/${id}/availability${qs({ from: 1, to: stopsCount })}`),
  })

  const orders = useQuery({
    queryKey: ['orders', 'trip', id],
    refetchInterval: 4_000,
    queryFn: () => api<Page<Order>>('GET', `/api/order/orders${qs({ tripId: id, size: 100 })}`),
  })

  if (detail.isLoading) return <Loading />
  if (detail.error || !detail.data) return <ErrorBox error={detail.error ?? new Error('Рейс не найден')} />

  const { trip, stops, carriages } = detail.data
  const list = orders.data?.content ?? []
  const paid = list.filter((o) => o.status === 'CONFIRMED').length
  const unpaid = list.filter((o) => o.status === 'PENDING' || o.status === 'RESERVED').length
  const totalSeats = carriages.reduce((sum, c) => sum + c.seatsCount, 0)

  return (
    <>
      <div className="page-head">
        <h2>
          <Link to="/trips" className="back">
            ←
          </Link>{' '}
          Рейс №{trip.id} <TripBadge status={trip.status} />
        </h2>
        {trip.status === 'SCHEDULED' && (
          <button className="btn danger" onClick={() => setCancelling(true)}>
            Отменить рейс
          </button>
        )}
      </div>

      {trip.status === 'CANCELLED' && (
        <div className="alert">Рейс отменён. Оплаченные заказы получают возврат 100%, неоплаченные отменяются автоматически.</div>
      )}

      <div className="grid2">
        <Card title="Рейс">
          <dl>
            <dt>Маршрут</dt>
            <dd>
              {trip.from.name} → {trip.to.name}
            </dd>
            <dt>Код маршрута</dt>
            <dd>
              {trip.routeCode} · {trip.routeName}
            </dd>
            <dt>Поезд</dt>
            <dd>{trip.trainNumber}</dd>
            <dt>Отправление</dt>
            <dd>{dateTime(trip.departureAt)}</dd>
            <dt>Прибытие</dt>
            <dd>{dateTime(trip.arrivalAt)}</dd>
          </dl>
        </Card>

        <Card title="Свободные места">
          {avail.isLoading && <Loading />}
          {avail.error && <div className="muted">Сервис мест пока не знает этот рейс.</div>}
          {avail.data && (
            <>
              <dl>
                <dt>Всего</dt>
                <dd>{avail.data.totalSeats}</dd>
                <dt>Свободно</dt>
                <dd>
                  <strong>{avail.data.freeSeats}</strong> на участке {trip.from.name} → {trip.to.name}
                </dd>
                <dt>Статус продаж</dt>
                <dd>{avail.data.status === 'OPEN' ? 'открыты' : 'закрыты'}</dd>
              </dl>
              <div className="bars" style={{ marginTop: 12 }}>
                {avail.data.byType.map((t) => (
                  <div className="bar-row" key={t.carriageType}>
                    <span className="bar-label">{CARRIAGE_LABELS[t.carriageType] ?? t.carriageType}</span>
                    <div className="bar-track">
                      <div className="bar-fill tone-info" style={{ width: `${t.total ? (t.free / t.total) * 100 : 0}%` }} />
                    </div>
                    <span className="bar-n">
                      {t.free}/{t.total}
                    </span>
                  </div>
                ))}
              </div>
            </>
          )}
        </Card>
      </div>

      <div className="grid2">
        <Card title="Расписание по станциям">
          <table>
            <thead>
              <tr>
                <th>№</th>
                <th>Станция</th>
                <th>Прибытие</th>
                <th>Отправление</th>
                <th className="num">Км</th>
              </tr>
            </thead>
            <tbody>
              {stops.map((s) => (
                <tr key={s.stopOrder}>
                  <td>{s.stopOrder}</td>
                  <td>{s.station.name}</td>
                  <td>{s.arrivalAt ? dateTime(s.arrivalAt) : <span className="muted">—</span>}</td>
                  <td>{s.departureAt ? dateTime(s.departureAt) : <span className="muted">—</span>}</td>
                  <td className="num">{s.distanceKm}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>

        <Card title={`Состав (${carriages.length} вагонов, ${totalSeats} мест)`}>
          <div className="chips">
            {carriages.map((c) => (
              <span className="chip" key={c.carriageNumber}>
                №{c.carriageNumber} · {CARRIAGE_LABELS[c.carriageTypeCode] ?? c.carriageTypeCode} · {c.seatsCount}
              </span>
            ))}
          </div>
          <p className="muted small-text">Снимок состава на момент создания рейса.</p>
        </Card>
      </div>

      <Card title={`Заказы рейса (${orders.data?.totalElements ?? 0})`}>
        <ErrorBox error={orders.error} />
        {list.length === 0 ? (
          <div className="muted">Заказов на этот рейс нет</div>
        ) : (
          <table className="clickable">
            <thead>
              <tr>
                <th>Заказ</th>
                <th>Участок</th>
                <th className="num">Билетов</th>
                <th className="num">Сумма</th>
                <th>Статус</th>
              </tr>
            </thead>
            <tbody>
              {list.map((o) => (
                <tr key={o.id} onClick={() => navigate(`/orders/${o.id}`)}>
                  <td>
                    <code>{shortId(o.id)}</code>
                  </td>
                  <td>
                    {o.from.name} → {o.to.name}
                  </td>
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
      </Card>

      {cancelling && (
        <FormModal
          title="Отмена рейса"
          danger
          submitLabel="Отменить рейс"
          onClose={() => setCancelling(false)}
          onSubmit={async () => {
            await api('POST', `/api/catalog/trips/${id}/cancel`)
            void queryClient.invalidateQueries({ queryKey: ['trip', id] })
            void queryClient.invalidateQueries({ queryKey: ['trips'] })
            void queryClient.invalidateQueries({ queryKey: ['orders'] })
          }}
        >
          {() => (
            <>
              <p>
                Рейс №{trip.id}, {trip.from.name} → {trip.to.name}, {dateTime(trip.departureAt)}.
              </p>
              <ul>
                <li>
                  Оплаченных заказов: <strong>{paid}</strong>. Каждый получит возврат <strong>100%</strong> независимо от времени до
                  отправления.
                </li>
                <li>
                  Неоплаченных заказов: <strong>{unpaid}</strong>. Они будут отменены, места освободятся.
                </li>
              </ul>
              <p className="muted small-text">
                Клиентам уйдут письма. Продажа билетов на рейс закроется. Действие нельзя отменить.
              </p>
            </>
          )}
        </FormModal>
      )}
    </>
  )
}
