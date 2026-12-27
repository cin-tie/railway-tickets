import { useState, type ChangeEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api'
import FormModal from '../../FormModal'
import { useCarriageTypes } from '../../queries'
import type { CarriageType } from '../../types'
import { Card, ErrorBox, Field, Loading } from '../../ui'

function TypeModal({ initial, onClose, onSaved }: { initial?: CarriageType; onClose: () => void; onSaved: () => void }) {
  const [v, setV] = useState({
    code: initial?.code ?? '',
    name: initial?.name ?? '',
    seatsCount: initial ? String(initial.seatsCount) : '',
  })
  const bind = (key: keyof typeof v) => ({
    value: v[key],
    required: true,
    onChange: (e: ChangeEvent<HTMLInputElement>) => setV({ ...v, [key]: e.target.value }),
  })

  return (
    <FormModal
      title={initial ? 'Изменить тип вагона' : 'Новый тип вагона'}
      onClose={onClose}
      onSubmit={async () => {
        const body = { code: v.code.trim().toUpperCase(), name: v.name, seatsCount: Number(v.seatsCount) }
        if (initial) await api('PUT', `/api/catalog/carriage-types/${initial.id}`, body)
        else await api('POST', '/api/catalog/carriage-types', body)
        onSaved()
      }}
    >
      {(errors) => (
        <div className="form-grid">
          <Field label="Код" error={errors.code} hint="заглавные латинские буквы и _, например COUPE">
            <input {...bind('code')} maxLength={20} autoFocus />
          </Field>
          <Field label="Число мест" error={errors.seatsCount} hint="от 1 до 200">
            <input type="number" min={1} max={200} {...bind('seatsCount')} />
          </Field>
          <Field
            label="Название"
            error={errors.name}
            className="full"
            hint={initial ? 'если тип уже в составах и рейсах, менять можно только название' : undefined}
          >
            <input {...bind('name')} maxLength={50} />
          </Field>
        </div>
      )}
    </FormModal>
  )
}

export default function CarriageTypesTab() {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<CarriageType | 'new' | null>(null)
  const list = useCarriageTypes()

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['carriage-types'] })
    void queryClient.invalidateQueries({ queryKey: ['trains'] })
  }
  const remove = useMutation({
    mutationFn: (id: number) => api<void>('DELETE', `/api/catalog/carriage-types/${id}`),
    onSuccess: refresh,
  })

  return (
    <Card
      title="Типы вагонов"
      right={
        <button className="btn small" onClick={() => setEditing('new')}>
          Добавить тип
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
              <th className="num">Мест</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {list.data.map((t) => (
              <tr key={t.id}>
                <td>
                  <code>{t.code}</code>
                </td>
                <td>{t.name}</td>
                <td className="num">{t.seatsCount}</td>
                <td>
                  <div className="row-actions">
                    <button className="btn ghost small" onClick={() => setEditing(t)}>
                      Изменить
                    </button>
                    <button
                      className="btn ghost small"
                      disabled={remove.isPending}
                      onClick={() => {
                        if (window.confirm(`Удалить тип «${t.name}»?`)) remove.mutate(t.id)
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
        <TypeModal initial={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} onSaved={refresh} />
      )}
    </Card>
  )
}
