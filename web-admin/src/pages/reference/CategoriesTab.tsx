import { useState, type ChangeEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../../api'
import FormModal from '../../FormModal'
import type { PassengerCategory } from '../../types'
import { Card, ErrorBox, Field, Loading } from '../../ui'

function CategoryModal({ initial, onClose, onSaved }: { initial?: PassengerCategory; onClose: () => void; onSaved: () => void }) {
  const [v, setV] = useState({
    code: initial?.code ?? '',
    name: initial?.name ?? '',
    coefficient: initial ? String(initial.coefficient) : '1',
    maxAge: initial?.maxAge != null ? String(initial.maxAge) : '',
  })
  const bind = (key: keyof typeof v) => ({
    value: v[key],
    onChange: (e: ChangeEvent<HTMLInputElement>) => setV({ ...v, [key]: e.target.value }),
  })

  return (
    <FormModal
      title={initial ? 'Изменить категорию' : 'Новая категория'}
      onClose={onClose}
      onSubmit={async () => {
        const body = {
          code: v.code.trim().toUpperCase(),
          name: v.name,
          coefficient: Number(v.coefficient),
          maxAge: v.maxAge.trim() === '' ? null : Number(v.maxAge),
        }
        if (initial) await api('PUT', `/api/catalog/passenger-categories/${initial.code}`, body)
        else await api('POST', '/api/catalog/passenger-categories', body)
        onSaved()
      }}
    >
      {(errors) => (
        <div className="form-grid">
          <Field label="Код" error={errors.code} hint="заглавные латинские буквы и _">
            <input {...bind('code')} required disabled={!!initial} maxLength={20} autoFocus={!initial} />
          </Field>
          <Field label="Название" error={errors.name}>
            <input {...bind('name')} required maxLength={50} />
          </Field>
          <Field label="Коэффициент" error={errors.coefficient} hint="доля от полной цены: 0,50 значит половина">
            <input type="number" step="0.01" min={0} max={1} required {...bind('coefficient')} />
          </Field>
          <Field label="До какого возраста" error={errors.maxAge} hint="пусто: без ограничения (взрослая категория, она одна)">
            <input type="number" min={0} max={120} {...bind('maxAge')} />
          </Field>
        </div>
      )}
    </FormModal>
  )
}

export default function CategoriesTab() {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState<PassengerCategory | 'new' | null>(null)
  const list = useQuery({
    queryKey: ['categories'],
    queryFn: () => api<PassengerCategory[]>('GET', '/api/catalog/passenger-categories'),
  })

  const refresh = () => void queryClient.invalidateQueries({ queryKey: ['categories'] })
  const remove = useMutation({
    mutationFn: (code: string) => api<void>('DELETE', `/api/catalog/passenger-categories/${code}`),
    onSuccess: refresh,
  })

  return (
    <Card
      title="Категории пассажиров"
      right={
        <button className="btn small" onClick={() => setEditing('new')}>
          Добавить категорию
        </button>
      }
    >
      <p className="muted small-text">
        Категория определяется автоматически по дате рождения на день отправления: берётся категория с наименьшим возрастным
        пределом, который пассажир не превышает, иначе взрослая.
      </p>
      <ErrorBox error={list.error ?? remove.error} />
      {list.isLoading && <Loading />}
      {list.data && (
        <table>
          <thead>
            <tr>
              <th>Код</th>
              <th>Название</th>
              <th className="num">Коэффициент</th>
              <th className="num">До лет</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {list.data.map((c) => (
              <tr key={c.code}>
                <td>
                  <code>{c.code}</code>
                </td>
                <td>{c.name}</td>
                <td className="num">{c.coefficient.toFixed(2)}</td>
                <td className="num">{c.maxAge ?? 'без ограничения'}</td>
                <td>
                  <div className="row-actions">
                    <button className="btn ghost small" onClick={() => setEditing(c)}>
                      Изменить
                    </button>
                    <button
                      className="btn ghost small"
                      disabled={remove.isPending}
                      onClick={() => {
                        if (window.confirm(`Удалить категорию «${c.name}»?`)) remove.mutate(c.code)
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
        <CategoryModal initial={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} onSaved={refresh} />
      )}
    </Card>
  )
}
