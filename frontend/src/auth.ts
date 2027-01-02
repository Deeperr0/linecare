import { FirebaseError, initializeApp } from 'firebase/app'
import {
  connectAuthEmulator,
  indexedDBLocalPersistence,
  initializeAuth,
  onAuthStateChanged,
  signInWithEmailAndPassword,
  signOut as firebaseSignOut,
} from 'firebase/auth'

export type Role = 'operator' | 'engineer' | 'viewer'
/** Without a known role, a person can sign in but not do anything. */
export type User = { uid: string; name: string; role: Role | null }

// These two values only say which Firebase project this is. They are not secret.
const auth = initializeAuth(
  initializeApp({
    apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
    projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
  }),
  { persistence: indexedDBLocalPersistence },
)
const emulator = import.meta.env.VITE_AUTH_EMULATOR
if (emulator) connectAuthEmulator(auth, emulator, { disableWarnings: true })

const roleKey = (uid: string) => `linecare-role-${uid}`

function asRole(value: unknown): Role | null {
  return value === 'operator' || value === 'engineer' || value === 'viewer' ? value : null
}

/**
 * The role only decides which screen to show. The server reads it from the signed token on
 * every request. It is remembered because an old token can't be renewed without a connection.
 */
async function readRole(uid: string): Promise<Role | null> {
  try {
    const role = asRole((await auth.currentUser?.getIdTokenResult())?.claims.role)
    if (role) localStorage.setItem(roleKey(uid), role)
    else localStorage.removeItem(roleKey(uid))
    return role
  } catch {
    return asRole(localStorage.getItem(roleKey(uid)))
  }
}

export function watchUser(onChange: (user: User | null) => void): () => void {
  return onAuthStateChanged(auth, async (user) => {
    if (!user) return onChange(null)
    const role = await readRole(user.uid)
    if (auth.currentUser?.uid === user.uid) onChange({ uid: user.uid, name: user.displayName ?? 'No name', role })
  })
}

export const currentUid = () => auth.currentUser?.uid ?? null

/** Throws if nobody is signed in, or if an old token can't be renewed right now. */
export async function token(fresh = false): Promise<string> {
  if (!auth.currentUser) throw new Error('Nobody is signed in')
  return auth.currentUser.getIdToken(fresh)
}

export async function signIn(email: string, password: string): Promise<void> {
  try {
    await signInWithEmailAndPassword(auth, email.trim(), password)
  } catch (error) {
    throw new Error(signInMessage(error instanceof FirebaseError ? error.code : ''))
  }
}

function signInMessage(code: string): string {
  switch (code) {
    case 'auth/network-request-failed':
      return 'There is no connection. Connect once to sign in, after that the page also works offline.'
    case 'auth/too-many-requests':
      return 'Too many tries. Wait a few minutes, then try again.'
    case 'auth/invalid-email':
    case 'auth/invalid-credential':
    case 'auth/user-not-found':
    case 'auth/wrong-password':
      return "The email and password don't match. Check both and try again."
    default:
      return "Sign-in isn't working right now. Try again in a minute."
  }
}

export const signOut = () => firebaseSignOut(auth)

const viewerEmail = import.meta.env.VITE_VIEWER_EMAIL
const viewerPassword = import.meta.env.VITE_VIEWER_PASSWORD
/** The read-only account is public on purpose. */
export const signInAsViewer = viewerEmail && viewerPassword ? () => signIn(viewerEmail, viewerPassword) : null
