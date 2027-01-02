import { useEffect, useState } from 'react'
import { type User, watchUser } from './auth'
import { EngineerScreen } from './engineer/EngineerScreen'
import { OperatorScreen } from './operator/OperatorScreen'
import { SignIn } from './SignIn'
import { Header } from './ui/Header'

export function App() {
  // undefined: the browser is still looking up who was signed in.
  const [user, setUser] = useState<User | null>()
  useEffect(() => watchUser(setUser), [])

  if (user === undefined) return <p className="starting" role="status">Opening LineCare</p>
  if (user === null) return <SignIn />
  if (user.role === 'operator') return <OperatorScreen key={user.uid} user={user} />
  if (user.role === 'engineer' || user.role === 'viewer') return <EngineerScreen key={user.uid} user={user} />
  return (
    <>
      <Header user={user} />
      <main className="page">
        <h1>Your account has no role yet</h1>
        <p>Ask the person who runs LineCare to give you one. Then sign out and sign in again.</p>
      </main>
    </>
  )
}
