import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router-dom'
import { api, qs } from '../api'
import {
  CARRIAGE_LABELS,
  CATEGORY_LABELS,
  dateTime,
  DOCUMENT_LABELS,
  money,
  NOTIFICATION_LABELS,
  REASON_LABELS,
  shortId,
  STATUS_LABELS,
} from '../format'
import type { Notification, Order, Page, Payment, RefundPreview } from '../types'
import { Card, ErrorBox, Loading, StatusBadge } from '../ui'

const IN_PROGRESS = ['PENDING', 'RESERVED', 'REFUND_PENDING']

export default function OrderDetailPage() {
  const { id = '' } = useParams()
  const queryClient = useQueryClient()
  const [force, setForce] = useState(false)

  // пока заказ меняется (сага в процессе), перечитываем его каждые 2 секунды
  const order = useQuery({
    queryKey: ['order', id],
    queryFn: () => api<Order>('GET', `/api/order/orders/${id}`),
    refetchInterval: (q) => (IN_PROGRESS.includes(q.state.data?.status ?? '') ? 2_000 : false),
  })
  const status = order.data?.status

  const payment = useQuery({
    queryKey: ['payments', id],
    queryFn: () => api<Page<Payment>>('GET', `/api/payment/payments${qs({ orderId: id })}`),
    refetchInterval: 3_000,
  })

  const notifications = useQuery({
    queryKey: ['notifications', id],
    queryFn: () => api<Page<Notification>>('GET', `/api/notification/notifications${qs({ orderId: id })}`),
    refetchInterval: 4_000,
  })

  const preview = useQuery({
    queryKey: ['refund-preview', id, force],
    queryFn: () => api<RefundPreview>('GET', `/api/order/orders/${id}/refund-preview${qs({ force })}`),
    enabled: status === 'CONFIRMED',
  })

  const cancel = useMutation({
    mutationFn: () => api<Order>('POST', `/api/order/orders/${id}/cancel`, { force }),
    onSuccess: (updated) => {
      queryClient.setQueryData(['order', id], updated)
      void queryClient.invalidateQueries({ queryKey: ['payments', id] })
      void queryClient.invalidateQueries({ queryKey: ['orders'] })
      void queryClient.invalidateQueries({ queryKey: ['stats'] })
    },
  })

  const o = order.data
  if (order.isLoading) return <Loading />
  if (order.error || !o) return <ErrorBox error={order.error ?? new Error('Заказ не найден')} />

  const pay = payment.data?.content[0]
  const p = preview.data

  const onCancel = () => {
    const text =
      status === 'CONFIRMED'
        ? `Оформить возврат ${money(p?.amount, o.currency)}${force ? ' (принудительно)' : ''}?`
        : 'Отменить заказ?'
    if (window.confirm(text)) cancel.mutate()
  }

  return (
    <>
      <div className="page-head">
        <h2>
          <Link to="/orders" className="back">
            ←
          </Link>{' '}
          Заказ <code>{shortId(o.id)}</code> <StatusBadge status={o.status} />
        </h2>
        <span className="muted small-text">{o.id}</span>
      </div>

      <div className="grid2">
        <Card title="Рейс">
          <dl>
            <dt>Маршрут</dt>
            <dd>
              {o.from.name} → {o.to.name}
            </dd>
            <dt>Поезд</dt>
            <dd>
              {o.trainNumber} <span className="muted">(рейс №{o.tripId})</span>
            </dd>
            <dt>Отправление</dt>
            <dd>{dateTime(o.departureAt)}</dd>
            <dt>Прибытие</dt>
            <dd>{dateTime(o.arrivalAt)}</dd>
            <dt>Оформил</dt>
            <dd>
              {o.createdBy}, {dateTime(o.createdAt)}
            </dd>
            <dt>Почта клиента</dt>
            <dd>{o.contactEmail}</dd>
            {o.expiresAt && (
              <>
                <dt>Оплатить до</dt>
                <dd>{dateTime(o.expiresAt)}</dd>
              </>
            )}
            {o.cancelReason && (
              <>
                <dt>Причина</dt>
                <dd>{REASON_LABELS[o.cancelReason] ?? o.cancelReason}</dd>
              </>
            )}
          </dl>
        </Card>

        <Card title="Оплата">
          <dl>
            <dt>Сумма заказа</dt>
            <dd>
              <strong>{money(o.totalAmount, o.currency)}</strong>
            </dd>
            {o.refundAmount !== null && (
              <>
                <dt>К возврату</dt>
                <dd>{money(o.refundAmount, o.currency)}</dd>
              </>
            )}
            <dt>Платёж</dt>
            <dd>
              {pay ? (
                <>
                  <StatusBadge status={pay.status} />
                  {pay.failureReason && <span className="muted"> · {pay.failureReason}</span>}
                </>
              ) : (
                <span className="muted">ещё не создан</span>
              )}
            </dd>
            {pay && pay.refundedAmount > 0 && (
              <>
                <dt>Возвращено</dt>
                <dd>{money(pay.refundedAmount, pay.currency)}</dd>
              </>
            )}
            {pay?.processedBy && (
              <>
                <dt>Обработал</dt>
                <dd>
                  <code>{pay.processedBy}</code>
                </dd>
              </>
            )}
          </dl>

          {status === 'REFUND_PENDING' && (
            <div className="note">Возврат оформлен и ждёт платёжный сервис. Страница обновится сама.</div>
          )}

          {(status === 'PENDING' || status === 'RESERVED' || status === 'CONFIRMED') && (
            <div className="actions">
              {status === 'CONFIRMED' && (
                <>
                  {preview.isLoading && <span className="muted">Считаем возврат…</span>}
                  {p && (
                    <div className={p.allowed || force ? 'note' : 'alert'}>
                      {p.allowed ? (
                        <>
                          {p.message}: <strong>{money(p.amount, o.currency)}</strong>
                        </>
                      ) : (
                        p.message
                      )}
                    </div>
                  )}
                  <label className="check">
                    <input type="checkbox" checked={force} onChange={(e) => setForce(e.target.checked)} />
                    Принудительный возврат 100%
                  </label>
                </>
              )}
              <button
                className="btn danger"
                disabled={cancel.isPending || (status === 'CONFIRMED' && (!p || (!p.allowed && !force)))}
                onClick={onCancel}
              >
                {status === 'CONFIRMED' ? 'Оформить возврат' : 'Отменить заказ'}
              </button>
              <ErrorBox error={cancel.error} />
            </div>
          )}
        </Card>
      </div>

      <Card title={`Билеты (${o.tickets.length})`}>
        <table>
          <thead>
            <tr>
              <th>Номер</th>
              <th>Вагон / место</th>
              <th>Категория</th>
              <th>Пассажир</th>
              <th>Документ</th>
              <th className="num">Цена</th>
              <th>Статус</th>
            </tr>
          </thead>
          <tbody>
            {o.tickets.map((t) => (
              <tr key={t.id}>
                <td>{t.ticketNumber ? <code>{t.ticketNumber}</code> : <span className="muted">—</span>}</td>
                <td>
                  {t.carriageNumber} / {t.seatNumber}
                  <div className="muted small-text">{CARRIAGE_LABELS[t.carriageType] ?? t.carriageType}</div>
                </td>
                <td>{CATEGORY_LABELS[t.category] ?? t.category}</td>
                <td>
                  {t.passenger}
                  <div className="muted small-text">
                    {t.birthDate} · {t.phone}
                  </div>
                </td>
                <td>
                  {t.documentNumber}
                  <div className="muted small-text">{DOCUMENT_LABELS[t.documentType] ?? t.documentType}</div>
                </td>
                <td className="num">{money(t.price, o.currency)}</td>
                <td>
                  <StatusBadge status={t.status} />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </Card>

      <div className="grid2">
        <Card title="История статусов">
          <ol className="timeline">
            {(o.history ?? []).map((h, i) => (
              <li key={i}>
                <div>
                  <strong>{STATUS_LABELS[h.to] ?? h.to}</strong>
                  {h.reason && <span className="muted"> — {REASON_LABELS[h.reason] ?? h.reason}</span>}
                </div>
                <div className="muted small-text">
                  {dateTime(h.at)} · {h.actor}
                </div>
              </li>
            ))}
          </ol>
        </Card>

        <Card title="Письма клиенту">
          {notifications.data && notifications.data.content.length === 0 && (
            <div className="muted">Писем пока нет</div>
          )}
          {notifications.data?.content.map((n) => (
            <div className="mail" key={n.id}>
              <div>
                <strong>{NOTIFICATION_LABELS[n.kind] ?? n.kind}</strong> <StatusBadge status={n.status} />
              </div>
              <div className="muted small-text">{n.subject}</div>
              <div className="muted small-text">
                {n.recipient} · попыток {n.attempts}
                {n.sentAt && ` · ${dateTime(n.sentAt)}`}
              </div>
              {n.error && <div className="small-text err">{n.error}</div>}
            </div>
          ))}
        </Card>
      </div>
    </>
  )
}
