import { problem, request } from '../api'
import { currentUid } from '../auth'
import type { Line, Reason } from '../catalog'
import { createQueue, indexedDbStorage, type QueueItem } from '../offline-queue'

export type RecordedStop = {
  line: Line
  startedAt: string
  endedAt: string
  reason: Reason
  machineStopId: string | null
}
export type UnsentStop = QueueItem<RecordedStop>

export const stopQueue = createQueue<RecordedStop>({
  storage: indexedDbStorage('linecare-stops'),
  owner: currentUid,
  async send(item, freshSignIn) {
    const response = await request('PUT', `/api/stops/${item.id}`, item.data, freshSignIn)
    if (response.ok) return { status: response.status }
    const message = (await problem(response))?.detail
    return { status: response.status, ...(message ? { message } : {}) }
  },
})
