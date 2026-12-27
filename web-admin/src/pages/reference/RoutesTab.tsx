import { useState, type ChangeEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api'
import { offsetText } from '../../format'
import FormModal from '../../FormModal'
import { useRoutes, useStations, useTrains } from '../../queries'
import type { RouteFull } from '../../types'
import { Badge, Card, ErrorBox, Field, Loading } from '../../ui'

function RouteModal({ initial, onClose, onSaved }: { initial?: RouteFull; onClose: () => void; onSaved: () => void }) {
  const trains = useTrains()
  const [v, setV] = useState({
    code: initial?.code ?? '',
    name: initial?.name ?? '',
    trainId: initial ? String(initial.trainId) : '',
    active: initial?.active ?? true,
  })
  const text = (key: 'code' | 'name') => ({
    value: v[key],
    required: true,
    onChange: (e: ChangeEvent<HTMLInputElement>) => setV({ ...v, [key]: e.target.value }),
  })

  return (
    <FormModal
      title={initial ? 'Изменить маршрут' : 'Новый маршрут'}
      onClose={onClose}
      onSubmit={async () => {
        const body = { code: v.code.trim().toUpperCase(), name: v.name, trainId: Number(v.trainId), active: v.active }
        if (initial) await api('PUT', `/api/catalog/routes/${initial.id}`, body)
        else await api('POST', '/api/catalog/routes', body)
        onSaved()
      }}
    >
      {(errors) => (
        <div className="form-grid">
          <Field label="Код" error={errors.code} hint="3–20 символов: заглавные латинские буквы, цифры, дефис">
            <input {...text('code')} maxLength={20} autoFocus />
          </Field>
          <Field label="Поезд" error={errors.trainId}>
            <select required value={v.trainId} onChange={(e) => setV({ ...v, trainId: e.target.value })}>
              <option value="">выберите поезд</option>
              {trains.data?.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.number}
                  {t.name ? ` — ${t.name}` : ''}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Название" error={errors.name} className="full">
            <input {...text('name')} maxLength={150} />
          </Field>
          <label className="check full">
            <input type="checkbox" checked={v.active} onChange={(e) => setV({ ...v, active: e.target.checked })} />
            Активен (на неактивный маршрут нельзя создавать рейсы)
          </label>
        </div>
      )}
    </FormModal>
  )
}

interface Row {
  station: string
  arr: string
  dep: string
  km: string
}

const num = (s: string): number | null => (s.trim() === '' ? null : Number(s))

function StopsModal({ route, onClose, onSaved }: { route: RouteFull; onClose: () => void; onSaved: () => void }) {
  const stations = useStations()
  const [rows, setRows] = useState<Row[]>(() =>
    route.stops.length >= 2
      ? route.stops.map((s) => ({
          station: s.stationCode,
          arr: s.arrivalOffsetMin?.toString() ?? '',
          dep: s.departureOffsetMin?.toString() ?? '',
          km: String(s.distanceKm),
        }))
      : [
          { station: '', arr: '', dep: '0', km: '0' },
          { station: '', arr: '', dep: '', km: '' },
        ],
  )

  const patch = (i: number, p: Partial<Row>) => setRows(rows.map((r, j) => (j === i ? { ...r, ...p } : r)))
  const move = (i: number, d: -1 | 1) => {
    const j = i + d
    if (j < 0 || j >= rows.length) return
    const next = [...rows]
    ;[next[i], next[j]] = [next[j], next[i]]
    setRows(next)
  }
  /** Новая остановка появляется перед конечной: конечная всегда последняя. */
  const add = () => {
    const next = [...rows]
    next.splice(rows.length - 1, 0, { station: '', arr: '', dep: '', km: '' })
    setRows(next)
  }

  return (
    <FormModal
      title={`Остановки маршрута ${route.code}`}
      wide
      onClose={onClose}
      onSubmit={async () => {
        if (rows.some((r) => !r.station)) throw new Error('Выберите станцию для каждой остановки')
        const stops = rows.map((r, i) => {
          const first = i === 0
          const last = i === rows.length - 1
          return {
            stationCode: r.station,
            arrivalOffsetMin: first ? null : num(r.arr),
            departureOffsetMin: last ? null : first ? 0 : num(r.dep),
            distanceKm: first ? 0 : (num(r.km) ?? 0),
          }
        })
        await api('PUT', `/api/catalog/routes/${route.id}/stops`, { stops })
        onSaved()
      }}
    >
      {() => (
        <>
          <p className="muted small-text">
            Время задаётся в минутах от отправления рейса с первой станции. Расписание описывается один раз, рейсы на каждый день
            создаются из него. Если по маршруту уже есть рейсы, остановки менять нельзя.
          </p>
          <div className="editor-row editor-stops editor-head">
            <span>Станция</span>
            <span>Прибытие, мин</span>
            <span>Отправление, мин</span>
            <span>От начала, км</span>
            <span>Время в пути</span>
            <span />
          </div>
          {rows.map((r, i) => {
            const first = i === 0
            const last = i === rows.length - 1
            const t = last ? num(r.arr) : first ? 0 : num(r.dep)
            return (
              <div className="editor-row editor-stops" key={i}>
                <select required value={r.station} onChange={(e) => patch(i, { station: e.target.value })}>
                  <option value="">выберите станцию</option>
                  {stations.data?.map((s) => (
                    <option key={s.code} value={s.code}>
                      {s.name}
                    </option>
                  ))}
                </select>
                <input type="number" min={0} disabled={first} value={first ? '' : r.arr} onChange={(e) => patch(i, { arr: e.target.value })} />
                <input type="number" min={0} disabled={last} value={first ? '0' : last ? '' : r.dep} onChange={(e) => patch(i, { dep: e.target.value })} />
                <input type="number" min={0} disabled={first} value={first ? '0' : r.km} onChange={(e) => patch(i, { km: e.target.value })} />
                <span className="muted small-text">{first ? 'старт' : offsetText(t)}</span>
                <div className="row-actions">
                  <button type="button" className="btn ghost small" disabled={i === 0} onClick={() => move(i, -1)}>
                    Вверх
                  </button>
                  <button type="button" className="btn ghost small" disabled={last} onClick={() => move(i, 1)}>
                    Вниз
                  </button>
                  <button
                    type="button"
                    className="btn ghost small"
                    disabled={rows.length <= 2}
                    onClick={() => setRows(rows.filter((_, j) => j !== i))}
                  >
                    Убрать
                  </button>
                </div>
              </div>
            )
          })}
          <button type="button" className="btn ghost small" onClick={add}>
            Добавить остановку
          </button>
        </>
      )}
    </FormModal>
  )
}

export default function RoutesTab() {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<RouteFull | 'new' | null>(null)
  const [stops, setStops] = useState<RouteFull | null>(null)
  const list = useRoutes()

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['routes'] })
    void queryClient.invalidateQueries({ queryKey: ['fares'] })
  }
  const remove = useMutation({
    mutationFn: (id: number) => api<void>('DELETE', `/api/catalog/routes/${id}`),
    onSuccess: refresh,
  })

  return (
    <Card
      title="Маршруты"
      right={
        <button className="btn small" onClick={() => setEditing('new')}>
          Добавить маршрут
        </button>
      }
    >
      <ErrorBox error={list.error ?? remove.error} />
      {list.isLoading && <Loading />}
      {list.data && (
        <table>
          <thead>
            <tr>
              <th>Код</th>
              <th>Маршрут</th>
              <th>Поезд</th>
              <th>Остановки</th>
              <th>Статус</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {list.data.map((r) => {
              const last = r.stops[r.stops.length - 1]
              return (
                <tr key={r.id}>
                  <td>
                    <code>{r.code}</code>
                  </td>
                  <td>{r.name}</td>
                  <td>{r.trainNumber}</td>
                  <td>
                    {r.stops.length === 0 ? (
                      <span className="muted">не заданы</span>
                    ) : (
                      <>
                        {r.stops.map((s) => s.stationName).join(' → ')}
                        <div className="muted small-text">
                          {r.stops.length} ост., {last.distanceKm} км, в пути {offsetText(last.arrivalOffsetMin)}
                        </div>
                      </>
                    )}
                  </td>
                  <td>{r.active ? <Badge tone="ok">активен</Badge> : <Badge tone="neutral">неактивен</Badge>}</td>
                  <td>
                    <div className="row-actions">
                      <button className="btn ghost small" onClick={() => setStops(r)}>
                        Остановки
                      </button>
                      <button className="btn ghost small" onClick={() => setEditing(r)}>
                        Изменить
                      </button>
                      <button
                        className="btn ghost small"
                        disabled={remove.isPending}
                        onClick={() => {
                          if (window.confirm(`Удалить маршрут ${r.code}? Маршрут с рейсами или тарифами удалить нельзя.`)) remove.mutate(r.id)
                        }}
                      >
                        Удалить
                      </button>
                    </div>
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      )}
      {editing && (
        <RouteModal initial={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} onSaved={refresh} />
      )}
      {stops && <StopsModal route={stops} onClose={() => setStops(null)} onSaved={refresh} />}
    </Card>
  )
}
