import Keycloak from 'keycloak-js'

/** Клиент web-admin: публичный, Authorization Code + PKCE (настроен в realm-railway.json). */
export const keycloak = new Keycloak({
  url: (import.meta.env.VITE_KC_URL as string | undefined) ?? 'http://localhost:8180',
  realm: 'railway',
  clientId: 'web-admin',
})

/** Если пользователь не вошёл, браузер уходит на страницу входа Keycloak и возвращается уже с кодом. */
export function initAuth(): Promise<boolean> {
  return keycloak.init({
    onLoad: 'login-required',
    pkceMethod: 'S256',
    checkLoginIframe: false, // iframe проверки сессии не нужен и ломается при блокировке сторонних cookie
  })
}

/** Свежий токен для запроса. Токены живут около 5 минут: обновляем, если до конца меньше 30 секунд. */
export async function getToken(): Promise<string> {
  try {
    await keycloak.updateToken(30)
  } catch {
    await keycloak.login() // обновить не удалось (сессия истекла): повторный вход
  }
  if (!keycloak.token) {
    throw new Error('Нет токена авторизации')
  }
  return keycloak.token
}

export const isAdmin = (): boolean => keycloak.hasRealmRole('ADMIN')

export const username = (): string =>
  (keycloak.tokenParsed?.preferred_username as string | undefined) ?? '—'

export const logout = (): Promise<void> =>
  keycloak.logout({ redirectUri: window.location.origin + '/' })
