import './engineer.css'
import { ChartNoAxesColumn, CircleStop, LayoutDashboard, ListChecks, LogOut } from 'lucide-react'
import { type CSSProperties, useCallback, useEffect, useState } from 'react'
import type { FollowUp, StopList } from '../api'
import { signOut, type User } from '../auth'
import { Person } from '../ui/Badge'
import { Logo } from '../ui/Logo'
import { ThemeButton } from '../ui/ThemeButton'
import { useApi } from '../ui/useApi'
import { CausesPage } from './CausesPage'
import { DemoLine } from './DemoLine'
import { FollowUpsPage } from './FollowUpsPage'
import { OverviewPage } from './OverviewPage'
import { StopsPage } from './StopsPage'

const pages = [
  { path: '#/', name: 'Overview', Icon: LayoutDashboard },
  { path: '#/causes', name: 'Causes', Icon: ChartNoAxesColumn },
  { path: '#/stops', name: 'Stops', Icon: CircleStop },
  { path: '#/follow-ups', name: 'Follow-ups', Icon: ListChecks },
] as const

/** The part of the address after "#", so Back, reload and bookmarks work without a library. */
function useAddress() {
  const [hash, setHash] = useState(location.hash)
  useEffect(() => {
    const update = () => setHash(location.hash)
    window.addEventListener('hashchange', update)
    return () => window.removeEventListener('hashchange', update)
  }, [])
  const [path, query] = (hash || '#/').split('?')
  return { path, query }
}

export function EngineerScreen({ user }: { user: User }) {
  const { path, query } = useAddress()
  const [demoChanges, setDemoChanges] = useState(0)
  const demoChanged = useCallback(() => setDemoChanges((count) => count + 1), [])
  const canEdit = user.role === 'engineer'

  // Both are needed for the numbers in the menu, and the overview uses them too.
  const stops = useApi<StopList>('/api/stops?days=7')
  const followUps = useApi<FollowUp[]>('/api/follow-ups')
  const { reload: reloadStops } = stops
  const { reload: reloadFollowUps } = followUps
  useEffect(() => {
    void reloadStops()
    void reloadFollowUps()
  }, [path, reloadStops, reloadFollowUps])
  const counts: Record<string, number | undefined> = {
    '#/stops': stops.data?.stops.filter((stop) => stop.match === 'NEEDS_CHOICE').length,
    '#/follow-ups': followUps.data?.filter((each) => !each.closedAt).length,
  }

  return (
    <div className="app">
      <header className="sidebar">
        <a className="logo" href="#/"><Logo />LineCare</a>
        <nav aria-label="Pages" style={{ '--at': pages.findIndex((page) => page.path === path) } as CSSProperties}>
          {pages.map(({ path: target, name, Icon }) => (
            <a key={target} href={target} aria-current={target === path ? 'page' : undefined}>
              <Icon aria-hidden size={18} />{name}{' '}
              {counts[target] ? <span className="count">{counts[target]}<span className="sr-only"> open</span></span> : null}
            </a>
          ))}
        </nav>
        {canEdit ? <DemoLine onChange={demoChanged} /> : <p className="read-only">Read-only account</p>}
        <div className="account">
          <Person name={user.name} />
          <ThemeButton />
          <button className="icon" title="Sign out" onClick={() => void signOut()}><LogOut aria-hidden size={18} /><span className="sr-only">Sign out</span></button>
        </div>
      </header>
      <main key={path}>
        {path === '#/' ? <OverviewPage refresh={demoChanges} canEdit={canEdit} stops={stops} followUps={followUps} />
          : path === '#/causes' ? <CausesPage canEdit={canEdit} />
          : path === '#/stops' ? <StopsPage key={query} canEdit={canEdit} startWithReview={query === 'review'} />
          : path === '#/follow-ups' ? <FollowUpsPage canEdit={canEdit} />
          : (
            <>
              <h1>This page doesn't exist</h1>
              <p><a href="#/">Go to the overview</a></p>
            </>
          )}
      </main>
    </div>
  )
}
