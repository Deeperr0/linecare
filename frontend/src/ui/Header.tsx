import { Logo } from './Logo'
import { ThemeButton } from './ThemeButton'
import { LogOut } from 'lucide-react'
import type { ReactNode } from 'react'
import { signOut, type User } from '../auth'

export function Header({ user, children }: { user: User; children?: ReactNode }) {
  return (
    <header className="top">
      <a className="logo" href="#/"><Logo size={28} />LineCare</a>
      {children}
      <div className="who">
        <span>{user.name}</span>
        <ThemeButton />
        <button className="quiet" onClick={() => void signOut()}><LogOut aria-hidden size={18} />Sign out</button>
      </div>
    </header>
  )
}
