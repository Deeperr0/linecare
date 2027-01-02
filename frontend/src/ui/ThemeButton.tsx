import { Moon, Sun } from 'lucide-react'
import { useState } from 'react'

const key = 'linecare-theme'

/** Light unless this browser chose dark before. Without storage it still works, but only until the next reload. */
function savedDark() {
  try {
    return localStorage.getItem(key) === 'dark'
  } catch {
    return false
  }
}

function show(dark: boolean) {
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', dark ? '#1b232a' : '#cbdde9')
}

/** Called before the first drawing, so the page doesn't start in the wrong colours. */
export const showSavedTheme = () => show(savedDark())

export function ThemeButton() {
  const [dark, setDark] = useState(savedDark)
  const Icon = dark ? Sun : Moon

  function change() {
    setDark(!dark)
    show(!dark)
    try {
      localStorage.setItem(key, dark ? 'light' : 'dark')
    } catch {
      // Private windows can refuse storage. The choice then lasts until the next reload.
    }
  }

  return (
    <button className="icon quiet" aria-pressed={dark} title={dark ? 'Use light mode' : 'Use dark mode'} onClick={change}>
      <Icon aria-hidden size={18} /><span className="sr-only">Dark mode</span>
    </button>
  )
}
