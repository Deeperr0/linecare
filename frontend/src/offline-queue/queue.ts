/**
 * Keeps things safe on this device until the server has confirmed them.
 * Knows nothing about React, stops or LineCare. See README.md.
 */

export type QueueItem<T> = {
  /** Made on this device. Sending the same ID again must be harmless on the server. */
  id: string
  /** Who created it. Only this person's sign-in may send it. */
  owner: string
  data: T
  state: 'waiting' | 'needs-attention'
  attempts: number
  /** Milliseconds since 1970. Not sent before this moment. */
  nextTryAt: number
  /** The server's answer, if it refused the item. */
  refusal?: string
}

export type Storage<T> = {
  all(): Promise<QueueItem<T>[]>
  put(item: QueueItem<T>): Promise<void>
  remove(id: string): Promise<void>
}

/** What the server answered. No answer at all is an exception instead. */
export type Answer = { status: number; message?: string }

export type QueueOptions<T> = {
  storage: Storage<T>
  /** Sends one item. `freshSignIn` asks for a new token. Throws if there is no answer. */
  send(item: QueueItem<T>, freshSignIn: boolean): Promise<Answer>
  /** The signed-in person, or null. */
  owner(): string | null
  now?(): number
  random?(): number
}

export type Queue<T> = ReturnType<typeof createQueue<T>>

const FIRST_WAIT = 2_000
const LONGEST_WAIT = 5 * 60_000

export function createQueue<T>({ storage, send, owner, now = Date.now, random = Math.random }: QueueOptions<T>) {
  let items: readonly QueueItem<T>[] = []
  let running: Promise<void> | null = null
  let timer: ReturnType<typeof setTimeout> | undefined
  const listeners = new Set<() => void>()

  async function refresh() {
    items = await storage.all()
    listeners.forEach((listener) => listener())
  }

  /** Saves on this device first. Resolves once that is done, whether or not it was sent. */
  async function add(id: string, data: T): Promise<void> {
    const person = owner()
    if (!person) throw new Error('Nobody is signed in')
    await storage.put({ id, owner: person, data, state: 'waiting', attempts: 0, nextTryAt: 0 })
    await refresh()
    void flush()
  }

  /** Sends what is due. Calls at the same time share one run, so nothing is sent in parallel. */
  function flush(): Promise<void> {
    running ??= sendDue().finally(() => {
      running = null
      planNext()
    })
    return running
  }

  async function sendDue() {
    await refresh()
    for (;;) {
      const item = items.find(isDue)
      if (!item) return
      await sendOne(item)
      await refresh()
    }
  }

  function isMine(item: QueueItem<T>) {
    return item.state === 'waiting' && item.owner === owner()
  }

  function isDue(item: QueueItem<T>) {
    return isMine(item) && item.nextTryAt <= now()
  }

  async function sendOne(item: QueueItem<T>) {
    let answer: Answer
    try {
      answer = await send(item, false)
      if (answer.status === 401) answer = await send(item, true)
    } catch {
      return wait(item)
    }

    if (answer.status >= 200 && answer.status < 300) {
      // Only now. Until the server confirms, this device has the only copy.
      return storage.remove(item.id)
    }
    if (answer.status >= 500 || [401, 408, 429].includes(answer.status)) return wait(item)
    // The server understood and refused. Trying again would give the same answer.
    return storage.put({ ...item, state: 'needs-attention', refusal: answer.message ?? `Error ${answer.status}` })
  }

  /** 2, 4, 8 seconds and so on, up to 5 minutes, and a little random so tablets don't all call at once. */
  function wait(item: QueueItem<T>) {
    const pause = Math.min(LONGEST_WAIT, FIRST_WAIT * 2 ** Math.min(item.attempts, 20))
    return storage.put({ ...item, attempts: item.attempts + 1, nextTryAt: now() + pause * (1 + random() * 0.2) })
  }

  function planNext() {
    clearTimeout(timer)
    const times = items.filter(isMine).map((item) => item.nextTryAt)
    if (times.length > 0) timer = setTimeout(() => void flush(), Math.max(250, Math.min(...times) - now()))
  }

  /** Tries everything of this person again now, including refused items if an ID is given. */
  async function retry(id?: string): Promise<void> {
    await running
    for (const item of await storage.all()) {
      if (item.owner === owner() && (item.id === id || (!id && item.state === 'waiting'))) {
        await storage.put({ ...item, state: 'waiting', nextTryAt: 0 })
      }
    }
    return flush()
  }

  /** Deletes a refused item for good. Waiting items can't be deleted, they may already be saved. */
  async function discard(id: string): Promise<void> {
    await running
    const item = (await storage.all()).find((each) => each.id === id)
    if (item?.state === 'needs-attention' && item.owner === owner()) await storage.remove(id)
    await refresh()
  }

  return {
    add,
    flush,
    retry,
    discard,
    refresh,
    /** Always the same array until something changes. */
    items: () => items,
    subscribe(listener: () => void) {
      listeners.add(listener)
      return () => void listeners.delete(listener)
    },
    stop: () => clearTimeout(timer),
  }
}
