import { useState } from 'react'
import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { api, qs } from '../api'
import { DAYS, dateTime, isoDay } from '../format'
import FormModal from '../FormModal'
import { useRoutes } from '../queries'
import { TRIP_STATUSES, TripBadge } from '../tripUi'
import type { GenerateResult, Page, RouteFull, TripSummary } from '../types'
import { Card, ErrorBox, Field, Loading, Modal } from '../ui'

function CreateModal({ routes, onClose, onSaved }: { routes: RouteFull[]; onClose: () => void; onSaved: (id: number) => void }) {
  const [routeId, setRouteId] = useState(routes[0] ? String(routes[0].id) : '')
  const [at, setAt] = useState(`${isoDay(1)}T06:00`)

  return (
    <FormModal
      title="Новый рейс"
      submitLabel="Создать рейс"
      onClose={onClose}
      onSubmit={async () => {
        // datetime-local отдаёт «2027-01-05T06:00»: это местное время первой станции маршрута
        const departureAt = at.length === 16 ? `${at}:00` : at
        const created = await api<{ trip: { id: number } }>('POST', '/api/catalog/trips', { routeId: Number(routeId), departureAt })
        onSaved(created.trip.id)
      }}
    >
      {(errors) => (
        <div className="form-grid">
          <Field label="Маршрут" error={errors.routeId} className="full">
            <select required value={routeId} onChange={(e) => setRouteId(e.target.value)}>
              {routes.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.code} — {r.name} (поезд {r.trainNumber})
                </option>
              ))}
            </select>
          </Field>
          <Field label="Отправление с первой станции" error={errors.departureAt} hint="местное время станции, только будущее" className="full">
            <input type="datetime-local" required value={at} onChange={(e) => setAt(e.target.value)} />
          </Field>
          <div className="muted small-text full">
            Состав поезда копируется в рейс. Позже изменить состав поезда можно, уже созданные рейсы останутся прежними.
          </div>
        </div>
      )}
    </FormModal>
  )
}

function GenerateModal({ routes, onClose, onDone }: { routes: RouteFull[]; onClose: () => void; onDone: () => void }) {
  const [routeId, setRouteId] = useState(routes[0] ? String(routes[0].id) : '')
  const [fromDate, setFromDate] = useState(isoDay(1))
  const [toDate, setToDate] = useState(isoDay(30))
  const [days, setDays] = useState<string[]>(DAYS.map(([code]) => code))
  const [time, setTime] = useState('06:00')
  const [result, setResult] = useState<GenerateResult | null>(null)

  const toggle = (code: string) => setDays(days.includes(code) ? days.filter((d) => d !== code) : [...days, code])

  if (result) {
    return (
      <Modal title="Расписание создано" onClose={onClose}>
        <dl>
          <dt>Создано рейсов</dt>
          <dd>
            <strong>{result.created}</strong>
          </dd>
          <dt>Уже существовали</dt>
          <dd>{result.skippedExisting}</dd>
          <dt>Пропущено (прошлое)</dt>
          <dd>{result.skippedPast}</dd>
        </dl>
        <p className="muted small-text">Повторный запуск безопасен: уже существующие рейсы пропускаются.</p>
        <div className="form-actions">
          <button className="btn" onClick={onClose}>
            Готово
          </button>
        </div>
      </Modal>
    )
  }

  return (
    <FormModal
      title="Генерация расписания"
      submitLabel="Создать рейсы"
      closeOnSuccess={false}
      onClose={onClose}
      onSubmit={async () => {
        if (days.length === 0) throw new Error('Выберите хотя бы один день недели')
        const r = await api<GenerateResult>('POST', `/api/catalog/routes/${routeId}/trips/generate`, {
          fromDate,
          toDate,
          daysOfWeek: days,
          departureTime: time,
        })
        setResult(r)
        onDone()
      }}
    >
      {(errors) => (
        <div className="form-grid">
          <Field label="Маршрут" error={errors.routeId} className="full">
            <select required value={routeId} onChange={(e) => setRouteId(e.target.value)}>
              {routes.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.code} — {r.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="С даты" error={errors.fromDate}>
            <input type="date" required value={fromDate} onChange={(e) => setFromDate(e.target.value)} />
          </Field>
          <Field label="По дату" error={errors.toDate} hint="период не больше 366 дней">
            <input type="date" required min={fromDate} value={toDate} onChange={(e) => setToDate(e.target.value)} />
          </Field>
          <Field label="Время отправления" error={errors.departureTime} hint="местное время первой станции">
            <input type="time" required value={time} onChange={(e) => setTime(e.target.value)} />
          </Field>
          <div className="field full">
            <span className="field-label">Дни недели</span>
            <div className="days">
              {DAYS.map(([code, label]) => (
                <label key={code} className={`day${days.includes(code) ? ' on' : ''}`}>
                  <input type="checkbox" checked={days.includes(code)} onChange={() => toggle(code)} />
                  {label}
                </label>
              ))}
            </div>
            {errors.daysOfWeek && <span className="field-error">{errors.daysOfWeek}</span>}
          </div>
        </div>
      )}
    </FormModal>
  )
}

export default function TripsPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [routeId, setRouteId] = useState('')
  const [status, setStatus] = useState('')
  const [from, setFrom] = useState(isoDay(0))
  const [to, setTo] = useState(isoDay(30))
  const [page, setPage] = useState(0)
  const [modal, setModal] = useState<'create' | 'generate' | null>(null)

  const routes = useRoutes()
  const active = (routes.data ?? []).filter((r) => r.active)

  const trips = useQuery({
    queryKey: ['trips', routeId, status, from, to, page],
    queryFn: () => api<Page<TripSummary>>('GET', `/api/catalog/trips${qs({ routeId, status, from, to, page, size: 15 })}`),
    placeholderData: keepPreviousData,
  })

  const reset = <T,>(setter: (v: T) => void) => (v: T) => {
    setter(v)
    setPage(0)
  }
  const refresh = () => void queryClient.invalidateQueries({ queryKey: ['trips'] })

  return (
    <>
      <div className="page-head">
        <h2>Рейсы {trips.isFetching && <span className="muted small-text">обновление…</span>}</h2>
        <div className="row">
          <button className="btn ghost" disabled={active.length === 0} onClick={() => setModal('generate')}>
            Сгенерировать расписание
          </button>
          <button className="btn" disabled={active.length === 0} onClick={() => setModal('create')}>
            Создать рейс
          </button>
        </div>
      </div>

      <div className="filters">
        <select value={routeId} onChange={(e) => reset(setRouteId)(e.target.value)}>
          <option value="">Все маршруты</option>
          {routes.data?.map((r) => (
            <option key={r.id} value={r.id}>
              {r.code}
            </option>
          ))}
        </select>
        <select value={status} onChange={(e) => reset(setStatus)(e.target.value)}>
          <option value="">Все статусы</option>
          {TRIP_STATUSES.map(([code, label]) => (
            <option key={code} value={code}>
              {label}
            </option>
          ))}
        </select>
        <label>
          с
          <input type="date" value={from} max={to} onChange={(e) => reset(setFrom)(e.target.value)} />
        </label>
        <label>
          по
          <input type="date" value={to} min={from} onChange={(e) => reset(setTo)(e.target.value)} />
        </label>
      </div>

      <ErrorBox error={trips.error} />
      {trips.isLoading && <Loading />}

      {trips.data && (
        <Card>
          {trips.data.content.length === 0 ? (
            <div className="muted">Рейсов за выбранный период нет. Их можно создать вручную или сгенерировать по расписанию.</div>
          ) : (
            <table className="clickable">
              <thead>
                <tr>
                  <th>№</th>
                  <th>Маршрут</th>
                  <th>Отправление</th>
                  <th>Прибытие</th>
                  <th>Статус</th>
                </tr>
              </thead>
              <tbody>
                {trips.data.content.map((t) => (
                  <tr key={t.id} onClick={() => navigate(`/trips/${t.id}`)}>
                    <td>
                      <code>{t.id}</code>
                    </td>
                    <td>
                      {t.from.name} → {t.to.name}
                      <div className="muted small-text">
                        {t.routeCode} · поезд {t.trainNumber}
                      </div>
                    </td>
                    <td>{dateTime(t.departureAt)}</td>
                    <td>{dateTime(t.arrivalAt)}</td>
                    <td>
                      <TripBadge status={t.status} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <div className="pager">
            <button className="btn ghost small" disabled={page === 0} onClick={() => setPage(page - 1)}>
              ← Назад
            </button>
            <span className="muted">
              Страница {trips.data.page + 1} из {Math.max(trips.data.totalPages, 1)} · всего {trips.data.totalElements}
            </span>
            <button className="btn ghost small" disabled={page + 1 >= trips.data.totalPages} onClick={() => setPage(page + 1)}>
              Вперёд →
            </button>
          </div>
        </Card>
      )}

      {modal === 'create' && (
        <CreateModal
          routes={active}
          onClose={() => setModal(null)}
          onSaved={(id) => {
            refresh()
            navigate(`/trips/${id}`)
          }}
        />
      )}
      {modal === 'generate' && <GenerateModal routes={active} onClose={() => setModal(null)} onDone={refresh} />}
    </>
  )
}
