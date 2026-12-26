import { useSyncExternalStore } from 'react'

export type Theme = 'light' | 'dark'

const KEY = 'railway-theme'
const listeners = new Set<() => void>()

/** Источник истины: атрибут на <html>. Его же читает CSS. */
export function getTheme(): Theme {
  return document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light'
}

export function setTheme(theme: Theme): void {
  document.documentElement.dataset.theme = theme
  try {
    localStorage.setItem(KEY, theme)
  } catch {
    // приватный режим: тема сохранится только до закрытия вкладки
  }
  listeners.forEach((l) => l())
}

export function useTheme(): Theme {
  return useSyncExternalStore(
    (cb) => {
      listeners.add(cb)
      return () => listeners.delete(cb)
    },
    getTheme,
  )
}
