import { useRef, useState } from 'react'
import { signIn, signInAsViewer } from './auth'
import { Logo } from './ui/Logo'
import { Machine } from './ui/Machine'
import { useAction } from './ui/useAction'

export function SignIn() {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [missing, setMissing] = useState(false)
  const emailField = useRef<HTMLInputElement>(null)
  const passwordField = useRef<HTMLInputElement>(null)
  const login = useAction(() => signIn(email, password))
  const look = useAction(async () => signInAsViewer?.())
  const busy = login.busy || look.busy

  function submit() {
    const empty = !email.trim() ? emailField : !password ? passwordField : null
    setMissing(empty !== null)
    if (empty) empty.current?.focus()
    else void login.run()
  }

  return (
    <main className="sign-in">
      <div className="entry">
        <p className="logo"><Logo size={30} />LineCare</p>
        <h1>Sign in</h1>
        <form
          noValidate
          onSubmit={(event) => {
            event.preventDefault()
            submit()
          }}
        >
          <label>
            Email
            <input ref={emailField} type="email" autoComplete="username" value={email} aria-invalid={missing && !email.trim()}
              onChange={(event) => setEmail(event.target.value)} />
          </label>
          <label>
            Password
            <input ref={passwordField} type="password" autoComplete="current-password" value={password}
              aria-invalid={missing && !password} onChange={(event) => setPassword(event.target.value)} />
          </label>
          {missing && (!email.trim() || !password) && <p className="error" role="alert">Enter your email and password.</p>}
          {login.error && <p className="error" role="alert">{login.error}</p>}
          <button type="submit" className="primary" disabled={busy}>{login.busy ? 'Signing in' : 'Sign in'}</button>
        </form>
        {signInAsViewer && (
          <div className="guest">
            <button onClick={() => void look.run()} disabled={busy}>{look.busy ? 'Opening' : 'Look around without an account'}</button>
            {look.error && <p className="error" role="alert">{look.error}</p>}
          </div>
        )}
        <p className="hint">This is a demo. The factory and all of its data are invented.</p>
      </div>
      <div className="intro">
        <p>See what stops your production lines, and whether the fix worked.</p>
        <div className="scene"><Machine kind="filling" /><Machine kind="packing" /></div>
      </div>
    </main>
  )
}
