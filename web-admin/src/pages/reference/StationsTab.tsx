import { useState, type ChangeEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api'
import FormModal from '../../FormModal'
import { useStations } from '../../queries'
import type { StationFull } from '../../types'
import { Card, ErrorBox, Field, Loading } from '../../ui'

function StationModal({ initial, onClose, onSaved }: { initial?: StationFull; onClose: () => void; onSaved: () => void }) {
  const [v, setV] = useState({
    code: initial?.code ?? '',
    name: initial?.name ?? '',
    city: initial?.city ?? '',
    timezone: initial?.timezone ?? 'Europe/Minsk',
  })
  const bind = (key: keyof typeof v) => ({
    value: v[key],
    required: true,
    onChange: (e: ChangeEvent<HTMLInputElement>) => setV({ ...v, [key]: e.target.value }),
  })

  return (
    <FormModal
      title={initial ? 'Изменить станцию' : 'Новая станция'}
      onClose={onClose}
      onSubmit={async () => {
        const body = { ...v, code: v.code.trim().toUpperCase() }
        if (initial) await api('PUT', `/api/catalog/stations/${initial.id}`, body)
        else await api('POST', '/api/catalog/stations', body)
        onSaved()
      }}
    >
      {(errors) => (
        <div className="form-grid">
          <Field label="Код" error={errors.code} hint="2–10 символов: заглавные латинские буквы и цифры">
            <input {...bind('code')} maxLength={10} autoFocus />
          </Field>
          <Field label="Часовой пояс" error={errors.timezone} hint="например Europe/Minsk">
            <input {...bind('timezone')} list="timezones" />
            <datalist id="timezones">
              {['Europe/Minsk', 'Europe/Moscow', 'Europe/Vilnius', 'Europe/Warsaw', 'Europe/Kyiv', 'Europe/Riga'].map((z) => (
                <option key={z} value={z} />
              ))}
            </datalist>
          </Field>
          <Field label="Название" error={errors.name} className="full">
            <input {...bind('name')} maxLength={100} />
          </Field>
          <Field label="Город" error={errors.city} className="full">
            <input {...bind('city')} maxLength={100} />
          </Field>
        </div>
      )}
    </FormModal>
  )
}

export default function StationsTab() {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<StationFull | 'new' | null>(null)
  const list = useStations()

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['stations'] })
    void queryClient.invalidateQueries({ queryKey: ['routes'] })
  }
  const remove = useMutation({
    mutationFn: (id: number) => api<void>('DELETE', `/api/catalog/stations/${id}`),
    onSuccess: refresh,
  })

  return (
    <Card
      title={`Станции${list.data ? ` (${list.data.length})` : ''}`}
      right={
        <button className="btn small" onClick={() => setEditing('new')}>
          Добавить станцию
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
              <th>Название</th>
              <th>Город</th>
              <th>Часовой пояс</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {list.data.map((s) => (
              <tr key={s.id}>
                <td>
                  <code>{s.code}</code>
                </td>
                <td>{s.name}</td>
                <td>{s.city}</td>
                <td>{s.timezone}</td>
                <td>
                  <div className="row-actions">
                    <button className="btn ghost small" onClick={() => setEditing(s)}>
                      Изменить
                    </button>
                    <button
                      className="btn ghost small"
                      disabled={remove.isPending}
                      onClick={() => {
                        if (window.confirm(`Удалить станцию «${s.name}»? Станцию, которая входит в маршрут, удалить нельзя.`)) remove.mutate(s.id)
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
        <StationModal initial={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} onSaved={refresh} />
      )}
    </Card>
  )
}
