import { useState, type FormEvent, type ReactNode } from 'react'
import { ApiError } from './api'
import { ErrorBox, Modal } from './ui'

interface Props {
  title: string
  submitLabel?: string
  danger?: boolean
  wide?: boolean
  /** false: окно остаётся открытым после успеха (например, чтобы показать результат). */
  closeOnSuccess?: boolean
  onClose: () => void
  onSubmit: () => Promise<unknown>
  /** Получает ошибки сервера по полям: { lastName: '...' }. */
  children: (errors: Record<string, string>) => ReactNode
}

/** Окно с формой: блокирует кнопку на время запроса и показывает ошибки API. */
export default function FormModal({
  title,
  submitLabel = 'Сохранить',
  danger = false,
  wide = false,
  closeOnSuccess = true,
  onClose,
  onSubmit,
  children,
}: Props) {
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [general, setGeneral] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setErrors({})
    setGeneral(null)
    try {
      await onSubmit()
      if (closeOnSuccess) onClose()
    } catch (err) {
      if (err instanceof ApiError && Object.keys(err.errors).length > 0) {
        setErrors(err.errors)
      }
      setGeneral(err instanceof Error ? err.message : 'Не удалось выполнить операцию')
    } finally {
      setBusy(false)
    }
  }

  // ошибки вложенных полей (stops[1].distanceKm) не привязаны к одному input: выводим списком
  const nested = Object.entries(errors).filter(([key]) => /[.[]/.test(key))

  return (
    <Modal title={title} onClose={onClose}>
      <form onSubmit={(e) => void submit(e)}>
        <div className={wide ? 'wide-content' : undefined}>{children(errors)}</div>
        {general && (
          <div style={{ marginTop: 12 }}>
            <ErrorBox error={new Error(general)} />
            {nested.length > 0 && (
              <ul className="err-list">
                {nested.map(([key, msg]) => (
                  <li key={key}>
                    {key}: {msg}
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}
        <div className="form-actions">
          <button type="button" className="btn ghost" onClick={onClose}>
            Отмена
          </button>
          <button type="submit" className={`btn${danger ? ' danger' : ''}`} disabled={busy}>
            {busy ? 'Выполняем…' : submitLabel}
          </button>
        </div>
      </form>
    </Modal>
  )
}
