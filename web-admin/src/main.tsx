import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import App from './App'
import { ApiError } from './api'
import { initAuth, isAdmin, logout, username } from './auth'
import ThemeToggle from './ThemeToggle'
import './styles/palette.css'
import './styles/base.css'

const root = createRoot(document.getElementById('root')!)

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      // ошибки клиента (4xx) повторять бессмысленно, сбои сервера пробуем ещё раз
      retry: (count, error) => !(error instanceof ApiError && error.status < 500 && error.status !== 0) && count < 2,
    },
  },
})

function Fullscreen({ title, text, action }: { title: string; text: string; action?: () => void }) {
  return (
    <div className="center-screen">
      <div className="card narrow">
        <h2>{title}</h2>
        <p className="muted">{text}</p>
        {action && (
          <button className="btn" onClick={action}>
            Выйти
          </button>
        )}
        <ThemeToggle />
      </div>
    </div>
  )
}

async function start() {
  try {
    await initAuth() // при необходимости перенаправляет на страницу входа Keycloak
  } catch {
    root.render(
      <Fullscreen
        title="Не удалось подключиться к Keycloak"
        text="Проверьте, что Keycloak запущен на localhost:8180, и обновите страницу."
      />,
    )
    return
  }

  if (!isAdmin()) {
    root.render(
      <Fullscreen
        title="Нет доступа"
        text={`Пользователь ${username()} не имеет роли «Администратор». Войдите под учётной записью администратора.`}
        action={() => void logout()}
      />,
    )
    return
  }

  root.render(
    <StrictMode>
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
          <App />
        </BrowserRouter>
      </QueryClientProvider>
    </StrictMode>,
  )
}

void start()
