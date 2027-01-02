import 'fake-indexeddb/auto'
import { beforeEach, expect, test } from 'vitest'
import { type Answer, createQueue, indexedDbStorage, type QueueItem } from '.'

let time: number
let user: string | null
let sent: { id: string; fresh: boolean }[]
let answers: (Answer | 'no answer')[]
let database = 0

beforeEach(() => {
  time = 1_000_000
  user = 'anna'
  sent = []
  answers = []
  database++
})

/** A new queue on the same database is what a page reload gives us. */
function openQueue() {
  const queue = createQueue<string>({
    storage: indexedDbStorage(`test-${database}`),
    owner: () => user,
    now: () => time,
    random: () => 0,
    send: async (item: QueueItem<string>, fresh) => {
      sent.push({ id: item.id, fresh })
      const answer = answers.shift() ?? { status: 201 }
      if (answer === 'no answer') throw new TypeError('Failed to fetch')
      return answer
    },
  })
  return Object.assign(queue, {
    async addAndSend(id: string) {
      await queue.add(id, 'data')
      await queue.flush()
      queue.stop()
    },
  })
}

test('removes an item once the server confirmed it', async () => {
  const queue = openQueue()
  await queue.addAndSend('a')
  expect(sent).toEqual([{ id: 'a', fresh: false }])
  expect(queue.items()).toEqual([])
})

test('a lost reply keeps the item, also after a reload, and sends the same ID again', async () => {
  answers = ['no answer']
  await openQueue().addAndSend('a')

  const afterReload = openQueue()
  await afterReload.refresh()
  expect(afterReload.items()).toHaveLength(1)

  time += 2_000
  await afterReload.flush()
  expect(sent.map((each) => each.id)).toEqual(['a', 'a'])
  expect(afterReload.items()).toEqual([])
})

test('waits longer after every failure, but never more than 5 minutes', async () => {
  answers = Array.from({ length: 12 }, () => ({ status: 503 }))
  const queue = openQueue()
  await queue.addAndSend('a')
  const waits: number[] = []
  for (let i = 0; i < 10; i++) {
    const wait = queue.items()[0]!.nextTryAt - time
    waits.push(wait / 1000)
    time += wait - 1
    await queue.flush()
    expect(sent).toHaveLength(i + 1)
    time += 1
    await queue.flush()
  }
  queue.stop()
  expect(waits).toEqual([2, 4, 8, 16, 32, 64, 128, 256, 300, 300])
})

test('asks for a fresh sign-in once after 401', async () => {
  answers = [{ status: 401 }, { status: 201 }]
  const queue = openQueue()
  await queue.addAndSend('a')
  expect(sent.map((each) => each.fresh)).toEqual([false, true])
  expect(queue.items()).toEqual([])
})

test('keeps the item if the fresh sign-in is refused too', async () => {
  answers = [{ status: 401 }, { status: 401 }]
  const queue = openQueue()
  await queue.addAndSend('a')
  expect(queue.items()[0]).toMatchObject({ state: 'waiting', attempts: 1 })
})

test('a refused item needs attention and does not block the next one', async () => {
  answers = [{ status: 409, message: 'Already used' }]
  const queue = openQueue()
  await queue.addAndSend('a')
  await queue.addAndSend('b')
  expect(queue.items()).toMatchObject([{ id: 'a', state: 'needs-attention', refusal: 'Already used' }])

  await queue.retry('a')
  expect(queue.items()).toEqual([])
})

test('only refused items can be deleted', async () => {
  answers = ['no answer', { status: 400 }]
  const queue = openQueue()
  await queue.addAndSend('waiting')
  await queue.addAndSend('refused')
  await queue.discard('waiting')
  await queue.discard('refused')
  expect(queue.items().map((item) => item.id)).toEqual(['waiting'])
})

test("never sends another person's items", async () => {
  answers = ['no answer']
  const queue = openQueue()
  await queue.addAndSend('a')
  user = 'ben'
  time += 60_000
  await queue.retry()
  expect(sent).toHaveLength(1)
  user = 'anna'
  await queue.retry()
  queue.stop()
  expect(sent).toHaveLength(2)
})

test('flushing twice at once sends once', async () => {
  const queue = openQueue()
  await queue.add('a', 'data')
  await Promise.all([queue.flush(), queue.flush(), queue.flush()])
  expect(sent).toHaveLength(1)
})
