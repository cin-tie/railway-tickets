import { useState, type ChangeEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api'
import { CARRIAGE_LABELS, TRAIN_KIND_LABELS } from '../../format'
import FormModal from '../../FormModal'
import { useCarriageTypes, useTrains } from '../../queries'
import type { Train } from '../../types'
import { Badge, Card, ErrorBox, Field, Loading } from '../../ui'

function TrainModal({ initial, onClose, onSaved }: { initial?: Train; onClose: () => void; onSaved: () => void }) {
  const [v, setV] = useState({
    number: initial?.number ?? '',
    name: initial?.name ?? '',
    kind: initial?.kind ?? 'FAST',
    active: initial?.active ?? true,
  })
  const text = (key: 'number' | 'name') => ({
    value: v[key],
    onChange: (e: ChangeEvent<HTMLInputElement>) => setV({ ...v, [key]: e.target.value }),
  })

  return (
    <FormModal
      title={initial ? 'Изменить поезд' : 'Новый поезд'}
      onClose={onClose}
      onSubmit={async () => {
        const body = { number: v.number.trim(), name: v.name.trim() || null, kind: v.kind, active: v.active }
        if (initial) await api('PUT', `/api/catalog/trains/${initial.id}`, body)
        else await api('POST', '/api/catalog/trains', body)
        onSaved()
      }}
    >
      {(errors) => (
        <div className="form-grid">
          <Field label="Номер" error={errors.number} hint="до 10 символов, уникален">
            <input {...text('number')} required maxLength={10} autoFocus />
          </Field>
          <Field label="Вид" error={errors.kind}>
            <select value={v.kind} onChange={(e) => setV({ ...v, kind: e.target.value })}>
              {Object.entries(TRAIN_KIND_LABELS).map(([code, label]) => (
                <option key={code} value={code}>
                  {label}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Название" error={errors.name} className="full">
            <input {...text('name')} maxLength={100} />
          </Field>
          <label className="check full">
            <input type="checkbox" checked={v.active} onChange={(e) => setV({ ...v, active: e.target.checked })} />
            Активен (на неактивный поезд нельзя создавать рейсы)
          </label>
        </div>
      )}
    </FormModal>
  )
}

interface Row {
  n: string
  type: string
}

function CarriagesModal({ train, onClose, onSaved }: { train: Train; onClose: () => void; onSaved: () => void }) {
  const types = useCarriageTypes()
  const [rows, setRows] = useState<Row[]>(
    train.carriages.length > 0
      ? train.carriages.map((c) => ({ n: String(c.carriageNumber), type: c.carriageTypeCode }))
      : [{ n: '1', type: '' }],
  )
  const seatsByType = Object.fromEntries((types.data ?? []).map((t) => [t.code, t.seatsCount]))
  const total = rows.reduce((sum, r) => sum + (seatsByType[r.type] ?? 0), 0)

  const patch = (i: number, p: Partial<Row>) => setRows(rows.map((r, j) => (j === i ? { ...r, ...p } : r)))
  const add = () => {
    const next = Math.max(0, ...rows.map((r) => Number(r.n) || 0)) + 1
    setRows([...rows, { n: String(next), type: rows[rows.length - 1]?.type ?? '' }])
  }

  return (
    <FormModal
      title={`Состав поезда ${train.number}`}
      wide
      onClose={onClose}
      onSubmit={async () => {
        await api('PUT', `/api/catalog/trains/${train.id}/carriages`, {
          carriages: rows.map((r) => ({ carriageNumber: Number(r.n), carriageTypeCode: r.type })),
        })
        onSaved()
      }}
    >
      {(errors) => (
        <>
          <p className="muted small-text">
            Состав заменяется целиком. Уже созданные рейсы хранят свою копию состава и не меняются.
          </p>
          <div className="editor-row editor-wagons editor-head">
            <span>Вагон №</span>
            <span>Тип</span>
            <span>Мест</span>
            <span />
          </div>
          {rows.map((r, i) => (
            <div className="editor-row editor-wagons" key={i}>
              <input type="number" min={1} max={99} required value={r.n} onChange={(e) => patch(i, { n: e.target.value })} />
              <select required value={r.type} onChange={(e) => patch(i, { type: e.target.value })}>
                <option value="">выберите тип</option>
                {types.data?.map((t) => (
                  <option key={t.code} value={t.code}>
                    {t.name} ({t.seatsCount} мест)
                  </option>
                ))}
              </select>
              <span className="muted">{seatsByType[r.type] ?? '—'}</span>
              <button type="button" className="btn ghost small" disabled={rows.length === 1} onClick={() => setRows(rows.filter((_, j) => j !== i))}>
                Убрать
              </button>
            </div>
          ))}
          {errors.carriages && <div className="field-error">{errors.carriages}</div>}
          <div className="row" style={{ marginTop: 8 }}>
            <button type="button" className="btn ghost small" onClick={add}>
              Добавить вагон
            </button>
            <span className="muted">
              Вагонов: {rows.length}, мест: <strong>{total}</strong>
            </span>
          </div>
        </>
      )}
    </FormModal>
  )
}

function compositionSummary(t: Train): string {
  const counts = new Map<string, number>()
  for (const c of t.carriages) counts.set(c.carriageTypeCode, (counts.get(c.carriageTypeCode) ?? 0) + 1)
  return [...counts.entries()].map(([code, n]) => `${CARRIAGE_LABELS[code] ?? code} ×${n}`).join(', ')
}

export default function TrainsTab() {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<Train | 'new' | null>(null)
  const [wagons, setWagons] = useState<Train | null>(null)
  const list = useTrains()

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['trains'] })
    void queryClient.invalidateQueries({ queryKey: ['routes'] })
  }
  const remove = useMutation({
    mutationFn: (id: number) => api<void>('DELETE', `/api/catalog/trains/${id}`),
    onSuccess: refresh,
  })

  return (
    <Card
      title="Поезда"
      right={
        <button className="btn small" onClick={() => setEditing('new')}>
          Добавить поезд
        </button>
      }
    >
      <ErrorBox error={list.error ?? remove.error} />
      {list.isLoading && <Loading />}
      {list.data && (
        <table>
          <thead>
            <tr>
              <th>Номер</th>
              <th>Название</th>
              <th>Вид</th>
              <th>Состав</th>
              <th className="num">Мест</th>
              <th>Статус</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {list.data.map((t) => (
              <tr key={t.id}>
                <td>
                  <code>{t.number}</code>
                </td>
                <td>{t.name ?? <span className="muted">—</span>}</td>
                <td>{TRAIN_KIND_LABELS[t.kind] ?? t.kind}</td>
                <td>
                  {t.carriages.length === 0 ? <span className="muted">состав не задан</span> : compositionSummary(t)}
                  {t.carriages.length > 0 && <div className="muted small-text">вагонов: {t.carriages.length}</div>}
                </td>
                <td className="num">{t.totalSeats}</td>
                <td>{t.active ? <Badge tone="ok">активен</Badge> : <Badge tone="neutral">неактивен</Badge>}</td>
                <td>
                  <div className="row-actions">
                    <button className="btn ghost small" onClick={() => setWagons(t)}>
                      Состав
                    </button>
                    <button className="btn ghost small" onClick={() => setEditing(t)}>
                      Изменить
                    </button>
                    <button
                      className="btn ghost small"
                      disabled={remove.isPending}
                      onClick={() => {
                        if (window.confirm(`Удалить поезд ${t.number}? Поезд, назначенный на маршрут, удалить нельзя.`)) remove.mutate(t.id)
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
        <TrainModal initial={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} onSaved={refresh} />
      )}
      {wagons && <CarriagesModal train={wagons} onClose={() => setWagons(null)} onSaved={refresh} />}
    </Card>
  )
}
