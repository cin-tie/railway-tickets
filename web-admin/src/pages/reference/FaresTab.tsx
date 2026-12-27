import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, qs } from '../../api'
import { CARRIAGE_LABELS, rate } from '../../format'
import FormModal from '../../FormModal'
import { useCarriageTypes, useRoutes } from '../../queries'
import type { Fare } from '../../types'
import { Badge, Card, ErrorBox, Field, Loading } from '../../ui'

function FareModal({
  initial,
  defaultRoute,
  onClose,
  onSaved,
}: {
  initial?: Fare
  defaultRoute: string
  onClose: () => void
  onSaved: () => void
}) {
  const routes = useRoutes()
  const types = useCarriageTypes()
  const [v, setV] = useState({
    routeId: initial ? String(initial.routeId) : defaultRoute,
    type: initial?.carriageTypeCode ?? '',
    price: initial ? String(initial.pricePerKm) : '',
    from: initial?.validFrom ?? new Date().toISOString().slice(0, 10),
    to: initial?.validTo ?? '',
  })

  return (
    <FormModal
      title={initial ? 'Изменить тариф' : 'Новый тариф'}
      onClose={onClose}
      onSubmit={async () => {
        const body = {
          routeId: Number(v.routeId),
          carriageTypeCode: v.type,
          pricePerKm: Number(v.price),
          validFrom: v.from,
          validTo: v.to || null,
        }
        if (initial) await api('PUT', `/api/catalog/fares/${initial.id}`, body)
        else await api('POST', '/api/catalog/fares', body)
        onSaved()
      }}
    >
      {(errors) => (
        <div className="form-grid">
          <Field label="Маршрут" error={errors.routeId}>
            <select required value={v.routeId} onChange={(e) => setV({ ...v, routeId: e.target.value })}>
              <option value="">выберите маршрут</option>
              {routes.data?.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.code} — {r.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Тип вагона" error={errors.carriageTypeCode}>
            <select required value={v.type} onChange={(e) => setV({ ...v, type: e.target.value })}>
              <option value="">выберите тип</option>
              {types.data?.map((t) => (
                <option key={t.code} value={t.code}>
                  {t.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Цена за километр, BYN" error={errors.pricePerKm} hint="не больше 4 знаков после запятой, например 0,065">
            <input type="number" step="0.0001" min="0.0001" required value={v.price} onChange={(e) => setV({ ...v, price: e.target.value })} />
          </Field>
          <div />
          <Field label="Действует с" error={errors.validFrom}>
            <input type="date" required value={v.from} onChange={(e) => setV({ ...v, from: e.target.value })} />
          </Field>
          <Field label="Действует по" error={errors.validTo} hint="пусто: бессрочно">
            <input type="date" min={v.from} value={v.to} onChange={(e) => setV({ ...v, to: e.target.value })} />
          </Field>
        </div>
      )}
    </FormModal>
  )
}

export default function FaresTab() {
  const queryClient = useQueryClient()
  const [routeId, setRouteId] = useState('')
  const [editing, setEditing] = useState<Fare | 'new' | null>(null)
  const routes = useRoutes()

  const list = useQuery({
    queryKey: ['fares', routeId],
    queryFn: () => api<Fare[]>('GET', `/api/catalog/fares${qs({ routeId })}`),
  })

  const refresh = () => void queryClient.invalidateQueries({ queryKey: ['fares'] })
  const remove = useMutation({
    mutationFn: (id: number) => api<void>('DELETE', `/api/catalog/fares/${id}`),
    onSuccess: refresh,
  })

  const today = new Date().toISOString().slice(0, 10)
  const isActive = (f: Fare) => f.validFrom <= today && (!f.validTo || f.validTo >= today)

  return (
    <Card
      title="Тарифы"
      right={
        <div className="row">
          <select value={routeId} onChange={(e) => setRouteId(e.target.value)}>
            <option value="">Все маршруты</option>
            {routes.data?.map((r) => (
              <option key={r.id} value={r.id}>
                {r.code}
              </option>
            ))}
          </select>
          <button className="btn small" onClick={() => setEditing('new')}>
            Добавить тариф
          </button>
        </div>
      }
    >
      <p className="muted small-text">
        Цена билета = километры × тариф за километр × коэффициент категории пассажира, округление до копеек один раз в конце.
        Тарифы одного маршрута и типа вагона не могут пересекаться по датам. Без действующего тарифа билет на дату рейса не продаётся.
      </p>
      <ErrorBox error={list.error ?? remove.error} />
      {list.isLoading && <Loading />}
      {list.data && list.data.length === 0 && <div className="muted">Тарифов нет</div>}
      {list.data && list.data.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>Маршрут</th>
              <th>Тип вагона</th>
              <th className="num">BYN за км</th>
              <th>Действует с</th>
              <th>Действует по</th>
              <th>Сейчас</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {list.data.map((f) => (
              <tr key={f.id}>
                <td>
                  <code>{f.routeCode}</code>
                </td>
                <td>{CARRIAGE_LABELS[f.carriageTypeCode] ?? f.carriageTypeCode}</td>
                <td className="num">{rate(f.pricePerKm)}</td>
                <td>{f.validFrom}</td>
                <td>{f.validTo ?? <span className="muted">бессрочно</span>}</td>
                <td>{isActive(f) ? <Badge tone="ok">действует</Badge> : <Badge tone="neutral">не действует</Badge>}</td>
                <td>
                  <div className="row-actions">
                    <button className="btn ghost small" onClick={() => setEditing(f)}>
                      Изменить
                    </button>
                    <button
                      className="btn ghost small"
                      disabled={remove.isPending}
                      onClick={() => {
                        if (window.confirm('Удалить тариф?')) remove.mutate(f.id)
                      }}
                    >
                      Удалить
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {editing && (
        <FareModal
          initial={editing === 'new' ? undefined : editing}
          defaultRoute={routeId}
          onClose={() => setEditing(null)}
          onSaved={refresh}
        />
      )}
    </Card>
  )
}
