import { useEffect, useState, type FormEvent } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { api, qs } from '../api'
import { dateTime } from '../format'
import type { Account, Page } from '../types'
import { Badge, Card, ErrorBox, Loading, Modal, Field } from '../ui'

export default function PassengersPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [text, setText] = useState('')
  const [query, setQuery] = useState('') // значение поиска с задержкой, чтобы не слать запрос на каждую букву
  const [page, setPage] = useState(0)
  const [creating, setCreating] = useState(false)
  const [email, setEmail] = useState('')

  useEffect(() => {
    const t = setTimeout(() => {
      setQuery(text.trim())
      setPage(0)
    }, 350)
    return () => clearTimeout(t)
  }, [text])

  const { data, error, isLoading, isFetching } = useQuery({
    queryKey: ['accounts', query, page],
    queryFn: () => api<Page<Account>>('GET', `/api/passenger/accounts${qs({ query, page, size: 15 })}`),
    placeholderData: keepPreviousData,
  })

  const create = useMutation({
    mutationFn: () => api<Account>('POST', '/api/passenger/accounts', { email: email.trim() }),
    onSuccess: (account) => {
      void queryClient.invalidateQueries({ queryKey: ['accounts'] })
      navigate(`/passengers/${account.id}`)
    },
  })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    create.mutate()
  }

  return (
    <>
      <div className="page-head">
        <h2>Пассажиры {isFetching && <span className="muted small-text">обновление…</span>}</h2>
        <div className="filters">
          <input
            style={{ width: 320 }}
            placeholder="Email, фамилия, телефон или номер документа"
            value={text}
            onChange={(e) => setText(e.target.value)}
          />
          <button className="btn" onClick={() => setCreating(true)}>
            Новая учётная запись
          </button>
        </div>
      </div>

      <ErrorBox error={error} />
      {isLoading && <Loading />}

      {data && (
        <Card>
          {data.content.length === 0 ? (
            <div className="muted">Ничего не найдено. Можно завести новую учётную запись.</div>
          ) : (
            <table className="clickable">
              <thead>
                <tr>
                  <th>Email</th>
                  <th>Пассажиры</th>
                  <th>Вход</th>
                  <th>Создана</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((a) => (
                  <tr key={a.id} onClick={() => navigate(`/passengers/${a.id}`)}>
                    <td>
                      <strong>{a.email}</strong>
                    </td>
                    <td>
                      {a.travelers.length === 0 ? (
                        <span className="muted">не добавлены</span>
                      ) : (
                        a.travelers.map((t) => `${t.lastName} ${t.firstName}`).join(', ')
                      )}
                    </td>
                    <td>
                      {a.hasLogin ? <Badge tone="ok">есть вход</Badge> : <Badge tone="warn">без входа</Badge>}{' '}
                      {!a.active && <Badge tone="bad">заблокирована</Badge>}
                    </td>
                    <td>{dateTime(a.createdAt)}</td>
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
              Страница {data.page + 1} из {Math.max(data.totalPages, 1)} · всего {data.totalElements}
            </span>
            <button className="btn ghost small" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>
              Вперёд →
            </button>
          </div>
        </Card>
      )}

      {creating && (
        <Modal title="Новая учётная запись" onClose={() => setCreating(false)}>
          <form onSubmit={submit}>
            <p className="muted">
              Для клиента без аккаунта (оформление на кассе). Когда он зарегистрируется с этим же подтверждённым email,
              увидит все добавленные вами пассажиры.
            </p>
            <Field label="Email клиента">
              <input type="email" required autoFocus value={email} onChange={(e) => setEmail(e.target.value)} />
            </Field>
            <div style={{ marginTop: 12 }}>
              <ErrorBox error={create.error} />
            </div>
            <div className="form-actions">
              <button type="button" className="btn ghost" onClick={() => setCreating(false)}>
                Отмена
              </button>
              <button type="submit" className="btn" disabled={create.isPending}>
                Создать
              </button>
            </div>
          </form>
        </Modal>
      )}
    </>
  )
}
