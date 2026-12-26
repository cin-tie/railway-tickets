import { getToken } from './auth'

const API = (import.meta.env.VITE_API_URL as string | undefined) ?? 'http://localhost:8080'

/** Ошибка API: сервисы возвращают application/problem+json с полями detail и errors. */
export class ApiError extends Error {
  status: number
  errors: Record<string, string>

  constructor(status: number, message: string, errors: Record<string, string> = {}) {
    super(message)
    this.status = status
    this.errors = errors
  }
}

type Problem = { detail?: string; title?: string; errors?: Record<string, string> } | null

export async function api<T>(method: string, path: string, body?: unknown): Promise<T> {
  const token = await getToken()
  const headers: Record<string, string> = { Authorization: `Bearer ${token}` }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }

  let res: Response
  try {
    res = await fetch(`${API}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'Нет связи с сервером. Проверьте, что web-gateway запущен.')
  }

  if (res.status === 204) {
    return undefined as T
  }

  const text = await res.text()
  let data: unknown = null
  try {
    data = text ? JSON.parse(text) : null
  } catch {
    data = null
  }

  if (!res.ok) {
    const problem = data as Problem
    const fallback: Record<number, string> = {
      401: 'Сессия истекла, войдите заново',
      403: 'Недостаточно прав',
      502: 'Сервис ответил некорректно',
      503: 'Сервис временно недоступен',
      504: 'Сервис не ответил вовремя',
    }
    throw new ApiError(
      res.status,
      problem?.detail ?? problem?.title ?? fallback[res.status] ?? `Ошибка ${res.status}`,
      problem?.errors ?? {},
    )
  }
  return data as T
}

/** Собирает строку запроса, пропуская пустые значения. */
export function qs(params: Record<string, string | number | boolean | undefined | null>): string {
  const p = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      p.set(key, String(value))
    }
  }
  const s = p.toString()
  return s ? `?${s}` : ''
}
