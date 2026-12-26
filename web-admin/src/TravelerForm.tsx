import { useState, type ChangeEvent, type FormEvent } from 'react'
import { ApiError } from './api'
import { DOCUMENT_LABELS } from './format'
import type { Traveler, TravelerInput } from './types'
import { ErrorBox, Field } from './ui'

const EMPTY: TravelerInput = {
  lastName: '',
  firstName: '',
  middleName: '',
  birthDate: '',
  phone: '+375',
  documentType: 'PASSPORT_RB',
  documentNumber: '',
}

const DOCUMENT_HINTS: Record<string, string> = {
  PASSPORT_RB: '2 латинские буквы и 7 цифр, например MP1234567. Паспорт выдаётся с 14 лет',
  ID_CARD_RB: '2 латинские буквы и 7 цифр. ID-карта выдаётся с 14 лет',
  FOREIGN_PASSPORT: '6–12 латинских букв и цифр',
  BIRTH_CERTIFICATE: 'серия и номер, например I-ЖТ 123456. Только для пассажиров младше 14 лет',
}

interface Props {
  initial?: Traveler
  submitLabel?: string
  onSubmit: (values: TravelerInput) => Promise<unknown>
  onCancel: () => void
}

/** Все поля обязательны: без них билет оформить нельзя. Формат и правила проверяет сервер, мы показываем его ответ. */
export default function TravelerForm({ initial, submitLabel = 'Сохранить', onSubmit, onCancel }: Props) {
  const [v, setV] = useState<TravelerInput>(
    initial
      ? {
          lastName: initial.lastName,
          firstName: initial.firstName,
          middleName: initial.middleName,
          birthDate: initial.birthDate,
          phone: initial.phone,
          documentType: initial.documentType,
          documentNumber: initial.documentNumber,
        }
      : EMPTY,
  )
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [general, setGeneral] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const bind = (key: keyof TravelerInput) => ({
    value: v[key],
    onChange: (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => setV({ ...v, [key]: e.target.value }),
    required: true,
  })

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setErrors({})
    setGeneral(null)
    try {
      await onSubmit({ ...v })
    } catch (err) {
      if (err instanceof ApiError && Object.keys(err.errors).length > 0) {
        setErrors(err.errors) // ошибки по полям: подсвечиваем конкретные поля
      } else {
        setGeneral(err instanceof Error ? err.message : 'Не удалось сохранить')
      }
    } finally {
      setBusy(false)
    }
  }

  const today = new Date().toISOString().slice(0, 10)

  return (
    <form onSubmit={(e) => void submit(e)}>
      <div className="form-grid">
        <Field label="Фамилия" error={errors.lastName}>
          <input {...bind('lastName')} maxLength={80} autoFocus />
        </Field>
        <Field label="Имя" error={errors.firstName}>
          <input {...bind('firstName')} maxLength={80} />
        </Field>
        <Field label="Отчество" error={errors.middleName}>
          <input {...bind('middleName')} maxLength={80} />
        </Field>
        <Field label="Дата рождения" error={errors.birthDate} hint="по ней определяется детский или взрослый билет">
          <input type="date" {...bind('birthDate')} min="1900-01-01" max={today} />
        </Field>
        <Field label="Телефон" error={errors.phone} hint="например +375291234567" className="full">
          <input {...bind('phone')} inputMode="tel" placeholder="+375 29 123-45-67" />
        </Field>
        <Field label="Тип документа" error={errors.documentType}>
          <select {...bind('documentType')}>
            {Object.entries(DOCUMENT_LABELS).map(([code, label]) => (
              <option key={code} value={code}>
                {label}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Серия и номер" error={errors.documentNumber} hint={DOCUMENT_HINTS[v.documentType]}>
          <input {...bind('documentNumber')} maxLength={30} />
        </Field>
      </div>
      {general && (
        <div style={{ marginTop: 12 }}>
          <ErrorBox error={new Error(general)} />
        </div>
      )}
      <div className="form-actions">
        <button type="button" className="btn ghost" onClick={onCancel}>
          Отмена
        </button>
        <button type="submit" className="btn" disabled={busy}>
          {busy ? 'Сохраняем…' : submitLabel}
        </button>
      </div>
    </form>
  )
}
