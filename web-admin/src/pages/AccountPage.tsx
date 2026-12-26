import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api, qs } from '../api'
import { dateTime, DOCUMENT_LABELS, money, shortId } from '../format'
import TravelerForm from '../TravelerForm'
import type { Account, Order, Page, Traveler, TravelerInput } from '../types'
import { Badge, Card, ErrorBox, Loading, Modal, StatusBadge } from '../ui'

export default function AccountPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<Traveler | 'new' | null>(null)

  const account = useQuery({
    queryKey: ['account', id],
    queryFn: () => api<Account>('GET', `/api/passenger/accounts/${id}`),
  })

  const orders = useQuery({
    queryKey: ['orders', 'account', id],
    queryFn: () => api<Page<Order>>('GET', `/api/order/orders${qs({ accountId: id, size: 5 })}`),
  })

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['account', id] })
    void queryClient.invalidateQueries({ queryKey: ['accounts'] })
  }

  /** Ошибки сервера пробрасываются в форму: она подсветит нужные поля. */
  const save = async (values: TravelerInput) => {
    if (editing === 'new') {
      await api('POST', `/api/passenger/accounts/${id}/travelers`, values)
    } else if (editing) {
      await api('PUT', `/api/passenger/accounts/${id}/travelers/${editing.id}`, values)
    }
    setEditing(null)
    refresh()
  }

  const remove = useMutation({
    mutationFn: (travelerId: string) => api<void>('DELETE', `/api/passenger/accounts/${id}/travelers/${travelerId}`),
    onSuccess: refresh,
  })

  const toggleActive = useMutation({
    mutationFn: (active: boolean) => api<Account>('PUT', `/api/passenger/accounts/${id}/active`, { active }),
    onSuccess: refresh,
  })

  if (account.isLoading) return <Loading />
  if (account.error || !account.data) return <ErrorBox error={account.error ?? new Error('Учётная запись не найдена')} />
  const a = account.data

  return (
    <>
      <div className="page-head">
        <h2>
          <Link to="/passengers" className="back">
            ←
          </Link>{' '}
          {a.email}
        </h2>
        <div className="row">
          {a.hasLogin ? <Badge tone="ok">есть вход</Badge> : <Badge tone="warn">без входа</Badge>}
          {!a.active && <Badge tone="bad">заблокирована</Badge>}
          <button
            className="btn ghost"
            disabled={toggleActive.isPending}
            onClick={() => {
              const text = a.active ? 'Заблокировать учётную запись? Клиент не сможет войти и оформлять заказы.' : 'Разблокировать учётную запись?'
              if (window.confirm(text)) toggleActive.mutate(!a.active)
            }}
          >
            {a.active ? 'Заблокировать' : 'Разблокировать'}
          </button>
          <Link to={`/orders/new?account=${a.id}`} className="btn" aria-disabled={!a.active}>
            Оформить заказ
          </Link>
        </div>
      </div>
      <ErrorBox error={toggleActive.error ?? remove.error} />

      <Card
        title={`Пассажиры (${a.travelers.length})`}
        right={
          <button className="btn small" onClick={() => setEditing('new')}>
            Добавить пассажира
          </button>
        }
      >
        {a.travelers.length === 0 ? (
          <div className="muted">Пассажиров пока нет. Добавьте человека, на которого будут оформляться билеты.</div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>ФИО</th>
                <th>Дата рождения</th>
                <th>Телефон</th>
                <th>Документ</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {a.travelers.map((t) => (
                <tr key={t.id}>
                  <td>
                    <strong>{t.fullName}</strong> {t.self && <Badge tone="info">владелец</Badge>}
                  </td>
                  <td>{t.birthDate}</td>
                  <td>{t.phone}</td>
                  <td>
                    {t.documentNumber}
                    <div className="muted small-text">{DOCUMENT_LABELS[t.documentType] ?? t.documentType}</div>
                  </td>
                  <td className="num">
                    <button className="btn ghost small" onClick={() => setEditing(t)}>
                      Изменить
                    </button>{' '}
                    {!t.self && (
                      <button
                        className="btn ghost small"
                        disabled={remove.isPending}
                        onClick={() => {
                          if (window.confirm(`Удалить пассажира ${t.fullName}? Выданные билеты не изменятся.`)) remove.mutate(t.id)
                        }}
                      >
                        Удалить
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Card>

      <Card title="Последние заказы">
        {orders.data && orders.data.content.length === 0 && <div className="muted">Заказов нет</div>}
        {orders.data && orders.data.content.length > 0 && (
          <table className="clickable">
            <tbody>
              {orders.data.content.map((o) => (
                <tr key={o.id} onClick={() => navigate(`/orders/${o.id}`)}>
                  <td>
                    <code>{shortId(o.id)}</code>
                  </td>
                  <td>
                    {o.from.name} → {o.to.name}
                    <div className="muted small-text">{dateTime(o.departureAt)}</div>
                  </td>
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

      {editing && (
        <Modal title={editing === 'new' ? 'Новый пассажир' : 'Изменить пассажира'} onClose={() => setEditing(null)}>
          <TravelerForm
            initial={editing === 'new' ? undefined : editing}
            submitLabel={editing === 'new' ? 'Добавить' : 'Сохранить'}
            onSubmit={save}
            onCancel={() => setEditing(null)}
          />
        </Modal>
      )}
    </>
  )
}
