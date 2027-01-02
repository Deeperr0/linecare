#!/usr/bin/env node
// Creates the three demo accounts, deletes all stops and follow-ups, and fills in invented ones.
//
//   node scripts/demo-data.mjs --local               the emulators on this laptop
//   node scripts/demo-data.mjs --project <ID>        the real project, asks before deleting
//   node scripts/demo-data.mjs --project <ID> --accounts-only
//
// For the real project it uses your gcloud sign-in. The operator and engineer passwords come from
// Secret Manager and are never printed. Needs no packages.
import { execFileSync } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { readFileSync } from 'node:fs'
import { createInterface } from 'node:readline/promises'
import { parseArgs } from 'node:util'

const { values: options } = parseArgs({
  options: {
    local: { type: 'boolean', default: false },
    project: { type: 'string' },
    'accounts-only': { type: 'boolean', default: false },
  },
})
if (options.local === Boolean(options.project)) fail('Use either --local or --project <ID>.')
if (options.project && !/^[a-z][a-z0-9-]{4,28}[a-z0-9]$/.test(options.project)) fail('That is not a project ID.')

const local = options.local
const project = local ? 'demo-linecare' : options.project
const token = local ? 'owner' : gcloud('auth', 'print-access-token')
const authApi = `${local ? 'http://127.0.0.1:9099/' : 'https://'}identitytoolkit.googleapis.com/v1/projects/${project}`
const documents = `projects/${project}/databases/(default)/documents`
const firestore = `${local ? 'http://127.0.0.1:8085' : 'https://firestore.googleapis.com'}/v1/${documents}`
const DAY = 86_400_000

const viewer = Object.fromEntries(
  readFileSync(new URL('../frontend/.env.emulator', import.meta.url), 'utf8')
    .split('\n').filter((line) => line.startsWith('VITE_VIEWER_')).map((line) => line.split(/=(.*)/s).slice(0, 2)),
)
const accounts = [
  { email: 'operator@linecare.example', name: 'Olga Operator', role: 'operator' },
  { email: 'engineer@linecare.example', name: 'Emil Engineer', role: 'engineer' },
  { email: viewer.VITE_VIEWER_EMAIL, name: 'Viewer', role: 'viewer', password: viewer.VITE_VIEWER_PASSWORD },
]

const operatorUid = await createAccounts()
if (!options['accounts-only']) await resetData(operatorUid)
console.log('Done.')

async function createAccounts() {
  const uids = {}
  for (const { email, name, role, password } of accounts) {
    const secret = password
      ?? (local ? `local-${role}` : gcloud('secrets', 'versions', 'access', 'latest', `--secret=${role}-password`, `--project=${project}`))
    if (secret.length < 12) fail(`The ${role} password must have at least 12 characters.`)
    const found = (await api(`${authApi}/accounts:lookup`, { email: [email] })).users?.[0]
    const uid = found?.localId ?? (await api(`${authApi}/accounts`, { email, password: secret, displayName: name })).localId
    await api(`${authApi}/accounts:update`, {
      localId: uid, password: secret, displayName: name, emailVerified: true,
      customAttributes: JSON.stringify({ role }),
    })
    uids[role] = uid
    console.log(`Account ready: ${email} (${role})`)
  }
  return uids.operator
}

async function resetData(operatorUid) {
  if (!local) {
    const prompt = createInterface({ input: process.stdin, output: process.stdout })
    const answer = await prompt.question(`This deletes ALL stops and follow-ups in "${project}". Type the project ID to go on: `)
    prompt.close()
    if (answer.trim() !== project) fail('Nothing was deleted.')
  }
  const old = []
  for (const collectionId of ['corrections', 'stops', 'machineStops', 'followUps', 'demoLines']) {
    const rows = await api(`${firestore}:runQuery`, {
      structuredQuery: { from: [{ collectionId, allDescendants: true }], select: { fields: [{ fieldPath: '__name__' }] } },
    })
    old.push(...rows.filter((row) => row.document).map((row) => ({ delete: row.document.name })))
  }
  await commit(old)
  const fresh = inventData(operatorUid)
  await commit(fresh)
  console.log(`Deleted ${old.length} old entries and wrote ${fresh.length} invented ones.`)
}

/** 16 days on three lines. The same numbers every time, only the dates move along. */
function inventData(operatorUid) {
  const writes = []
  const random = seeded(7)
  const between = (low, high) => low + Math.floor(random() * (high - low + 1))
  const now = Date.now()
  const midnight = Math.floor(now / DAY) * DAY

  const plan = {
    // Jams were the problem, until the follow-up was closed 8 days ago.
    FILLING_1: (daysAgo) => [
      ...(daysAgo >= 8 ? [['MATERIAL_JAM', 18, 34], ['MATERIAL_JAM', 9, 20]] : daysAgo % 3 === 0 ? [['MATERIAL_JAM', 4, 9]] : []),
      ['CLEANING', 10, 16],
    ],
    PACKING_1: (daysAgo) => [['SENSOR_FAULT', 12, 31], ...(daysAgo % 2 ? [['QUALITY_CHECK', 6, 14]] : [['MISSING_MATERIAL', 8, 22]])],
    PACKING_2: (daysAgo) => [['CHANGEOVER', 15, 28], ...(daysAgo % 4 === 0 ? [['MACHINE_FAULT', 20, 45]] : []), ...(daysAgo % 5 === 0 ? [['OTHER', 3, 8]] : [])],
  }
  for (let daysAgo = 16; daysAgo >= 0; daysAgo--) {
    for (const [line, reasonsOf] of Object.entries(plan)) {
      let start = midnight - daysAgo * DAY + between(6 * 60, 8 * 60) * 60_000
      for (const [reason, low, high] of reasonsOf(daysAgo)) {
        const end = start + between(low, high) * 60_000
        if (end < now - 60_000) writes.push(...stop(line, reason, start, end, line === 'FILLING_1', operatorUid))
        start = end + between(90, 240) * 60_000
      }
    }
  }
  const yesterday = (hour, minute) => midnight - DAY + (hour * 60 + minute) * 60_000
  // Only the machine noticed this one.
  writes.push(machineStop(randomUUID(), yesterday(17, 5), yesterday(17, 19), null))
  // Two machine stops fit this one, so an engineer has to choose.
  writes.push(machineStop(randomUUID(), yesterday(18, 2), yesterday(18, 9), null))
  writes.push(machineStop(randomUUID(), yesterday(18, 14), yesterday(18, 21), null))
  writes.push(...stop('FILLING_1', 'SENSOR_FAULT', yesterday(18, 0), yesterday(18, 22), false, operatorUid, 'NEEDS_CHOICE'))

  writes.push(followUp('FILLING_1', 'MATERIAL_JAM', 'Mara Lindt', 15, -7, 8))
  writes.push(followUp('PACKING_2', 'CHANGEOVER', 'Jonas Beck', 3, 5, null))
  return writes

  function followUp(line, reason, assignee, createdDaysAgo, dueInDays, closedDaysAgo) {
    return write(`followUps/${randomUUID()}`, {
      lineId: line, reason, assignee,
      dueDate: new Date(now + dueInDays * DAY).toISOString().slice(0, 10),
      status: closedDaysAgo === null ? 'OPEN' : 'CLOSED',
      createdBy: 'Emil Engineer', createdAt: new Date(midnight - createdDaysAgo * DAY + 9 * 3_600_000),
      closedBy: closedDaysAgo === null ? null : 'Emil Engineer',
      closedAt: closedDaysAgo === null ? null : new Date(midnight - closedDaysAgo * DAY + 12 * 3_600_000),
    })
  }
}

function stop(line, reason, start, end, matched, operatorUid, status = matched ? 'MATCHED' : 'UNMATCHED') {
  const id = randomUUID()
  const machineId = matched ? randomUUID() : null
  // Operators tap a little after the machine has stopped.
  const reportedStart = matched ? start + 40_000 : start
  const reportedEnd = matched ? end + 55_000 : end
  return [
    write(`stops/${id}`, {
      lineId: line, startedAt: new Date(reportedStart), endedAt: new Date(reportedEnd),
      countedStart: new Date(start), countedEnd: new Date(end), originalReason: reason, reason,
      operatorUid, operatorName: 'Olga Operator', receivedAt: new Date(reportedEnd + 20_000),
      reportedMachineStopId: null, matchStatus: status, machineStopId: machineId, version: 1, exportPending: true,
    }),
    ...(matched ? [machineStop(machineId, start, end, id)] : []),
  ]
}

function machineStop(id, start, end, matchedStopId) {
  return write(`machineStops/${id}`, {
    lineId: 'FILLING_1', startedAt: new Date(start), endedAt: new Date(end), open: false, matchedStopId,
  })
}

function write(path, data) {
  return { update: { name: `${documents}/${path}`, fields: Object.fromEntries(Object.entries(data).map(([key, value]) => [key, typed(value)])) } }
}

function typed(value) {
  if (value === null) return { nullValue: null }
  if (value instanceof Date) return { timestampValue: value.toISOString() }
  if (typeof value === 'boolean') return { booleanValue: value }
  return typeof value === 'number' ? { integerValue: String(value) } : { stringValue: value }
}

async function commit(writes) {
  for (let i = 0; i < writes.length; i += 400) await api(`${firestore}:commit`, { writes: writes.slice(i, i + 400) })
}

async function api(url, body) {
  const response = await fetch(url, {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', 'X-Goog-User-Project': project },
    body: JSON.stringify(body),
  })
  const answer = await response.json()
  // Google's message, but never our request, because that can contain a password.
  if (!response.ok) fail(`${new URL(url).pathname}: ${answer.error?.message ?? answer[0]?.error?.message ?? response.status}`)
  return answer
}

function gcloud(...args) {
  return execFileSync('gcloud', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'inherit'] }).trim()
}

function seeded(seed) {
  return () => {
    seed = (seed * 1_103_515_245 + 12_345) % 2_147_483_648
    return seed / 2_147_483_648
  }
}

function fail(message) {
  console.error(message)
  process.exit(1)
}
