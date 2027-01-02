import type { ReactNode } from 'react'
import type { Loaded } from './useApi'

type Props<T> = {
  state: Loaded<T>
  children: (data: T) => ReactNode
}

/** Loading, error and content for one part of a page, so one failure doesn't hide the rest. */
export function Section<T>({ state: { data, error, loading, reload }, children }: Props<T>) {
  return (
    <>
      {error && (
        <div className="error with-action" role="alert">
          <p>{data === undefined ? error.message : `This may be out of date. ${error.message}`}</p>
          <button onClick={() => void reload()} disabled={loading}>Try again</button>
        </div>
      )}
      {data !== undefined ? children(data) : !error && (
        <div className="skeleton" role="status"><span className="sr-only">Loading</span><i /><i /><i /><i /></div>
      )}
    </>
  )
}
