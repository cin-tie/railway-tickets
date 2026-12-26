import { setTheme, useTheme } from './theme'

/** Переключатель «Светлая | Тёмная». Работает на любой странице, включая экраны без входа. */
export default function ThemeToggle() {
  const theme = useTheme()
  return (
    <div className="seg" role="group" aria-label="Тема оформления">
      <button type="button" className={theme === 'light' ? 'on' : ''} aria-pressed={theme === 'light'} onClick={() => setTheme('light')}>
        Светлая
      </button>
      <button type="button" className={theme === 'dark' ? 'on' : ''} aria-pressed={theme === 'dark'} onClick={() => setTheme('dark')}>
        Тёмная
      </button>
    </div>
  )
}
