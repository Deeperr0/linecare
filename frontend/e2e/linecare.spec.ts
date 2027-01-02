import { type Browser, expect, type Page, test } from '@playwright/test'

const accounts = {
  operator: ['operator@linecare.example', 'local-operator'],
  engineer: ['engineer@linecare.example', 'local-engineer'],
} as const

// Close every window after its test. Left open, they keep asking the server every 5 seconds.
test.afterEach(async ({ browser }) => {
  await Promise.all(browser.contexts().map((context) => context.close()))
})

async function signIn(browser: Browser, role: keyof typeof accounts): Promise<Page> {
  const page = await (await browser.newContext()).newPage()
  const [email, password] = accounts[role]
  await page.goto('/')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await expect(page.getByRole('button', { name: 'Sign out' })).toBeVisible()
  return page
}

async function recordStop(page: Page, line: string, reason: string) {
  await page.getByRole('combobox', { name: /^Line/ }).selectOption(line)
  await page.getByRole('button', { name: 'Line stopped' }).click()
  await page.getByRole('button', { name: reason }).click()
  await page.getByRole('button', { name: 'Running again' }).click()
}

/** The number of stops with this reason on this line, as the engineer sees it. */
async function countStops(page: Page, line: string, reason: string) {
  await page.goto('/#/stops')
  await page.reload()
  await page.getByRole('combobox', { name: /^Line/ }).selectOption(line)
  await expect(page.getByRole('table')).toBeVisible()
  await expect(page.locator('tbody tr:not(.day)').first()).toContainText(line)
  return page.locator('tbody tr').filter({ hasText: reason }).count()
}

test('from a stop to a closed follow-up', async ({ browser }) => {
  const operator = await signIn(browser, 'operator')
  await recordStop(operator, 'Packing line 1', 'Other')
  await expect(operator.getByText('Everything is sent')).toBeVisible()

  const engineer = await signIn(browser, 'engineer')
  await engineer.getByRole('link', { name: 'Stops' }).click()
  const row = engineer.locator('tbody tr').filter({ hasText: 'Packing line 1' }).filter({ hasText: 'Other' }).first()
  await row.getByRole('button', { name: /^Correct/ }).click()
  await engineer.getByRole('combobox', { name: /^New reason/ }).selectOption('Machine fault')
  await engineer.getByRole('button', { name: 'Save correction' }).click()
  await expect(engineer.getByText('Operator said other')).toBeVisible()

  await engineer.getByRole('link', { name: 'Causes' }).click()
  await engineer.getByRole('button', { name: /^Machine fault/ }).click()
  await engineer.getByRole('button', { name: 'Assign a follow-up for Machine fault' }).click()
  await engineer.getByRole('dialog').getByRole('combobox').selectOption('Packing line 1')
  await engineer.getByLabel('Who takes care of it').fill('Test Person')
  await engineer.getByRole('button', { name: 'Assign', exact: true }).click()
  const followUp = engineer.getByRole('listitem').filter({ hasText: 'Test Person' })
  await followUp.getByRole('button', { name: /^Close/ }).click()
  await engineer.getByRole('button', { name: 'Close follow-up' }).click()
  await expect(followUp.getByText('closed', { exact: false }).first()).toBeVisible()
  await expect(engineer.getByText('Not enough days yet', { exact: false })).toBeVisible()
  // The prepared example from the demo data has enough days. It was the newest when the page
  // opened, so it is already unfolded.
  const example = engineer.getByRole('listitem').filter({ hasText: 'Mara Lindt' })
  await expect(example.getByText('7 days after')).toBeVisible()
})

test('a stop recorded offline survives a reload and arrives once', async ({ browser }) => {
  const engineer = await signIn(browser, 'engineer')
  const before = await countStops(engineer, 'Packing line 2', 'Quality check')
  const operator = await signIn(browser, 'operator')
  await operator.evaluate(() => navigator.serviceWorker.ready)

  await operator.context().setOffline(true)
  await recordStop(operator, 'Packing line 2', 'Quality check')
  await expect(operator.getByText('1 not sent')).toBeVisible()
  await operator.reload()
  await expect(operator.getByText('1 not sent')).toBeVisible()

  await operator.context().setOffline(false)
  await expect(operator.getByText('Everything is sent')).toBeVisible({ timeout: 20_000 })
  expect(await countStops(engineer, 'Packing line 2', 'Quality check')).toBe(before + 1)
})

test('if the reply gets lost after saving, the repeat makes no second stop', async ({ browser }) => {
  const engineer = await signIn(browser, 'engineer')
  const before = await countStops(engineer, 'Packing line 2', 'Missing material')
  const operator = await signIn(browser, 'operator')
  const statuses: number[] = []
  await operator.route('**/api/stops/*', async (route) => {
    const response = await route.fetch()
    statuses.push(response.status())
    // The server has saved it, but the tablet never hears about it.
    if (statuses.length === 1) await route.abort('connectionreset')
    else await route.fulfill({ response })
  })

  await recordStop(operator, 'Packing line 2', 'Missing material')
  await expect(operator.getByText('1 not sent')).toBeVisible()
  await expect(operator.getByText('Everything is sent')).toBeVisible({ timeout: 20_000 })

  expect(statuses).toEqual([201, 200])
  expect(await countStops(engineer, 'Packing line 2', 'Missing material')).toBe(before + 1)
})

test('a double tap makes one stop', async ({ browser }) => {
  const engineer = await signIn(browser, 'engineer')
  const before = await countStops(engineer, 'Packing line 1', 'Cleaning')
  const operator = await signIn(browser, 'operator')
  await operator.getByRole('combobox', { name: /^Line/ }).selectOption('Packing line 1')
  await operator.getByRole('button', { name: 'Line stopped' }).click()
  await operator.getByRole('button', { name: 'Running again' }).click()
  await operator.getByRole('button', { name: 'Cleaning' }).dblclick()
  await expect(operator.getByText('Everything is sent')).toBeVisible()
  expect(await countStops(engineer, 'Packing line 1', 'Cleaning')).toBe(before + 1)
})

test('the viewer can look but not change anything', async ({ page }) => {
  let header = ''
  page.on('request', (request) => {
    if (request.url().includes('/api/')) header = request.headers().authorization ?? header
  })
  await page.goto('/')
  await page.getByRole('button', { name: 'Look around without an account' }).click()
  await expect(page.getByText('Read-only account')).toBeVisible()
  await expect(page.getByRole('group', { name: 'Filling line 1' })).toBeVisible()
  await expect(page.getByRole('button', { name: /demo line/ })).toHaveCount(0)
  await page.getByRole('link', { name: 'Causes', exact: true }).click()
  await expect(page.getByText('Each day for 2 weeks')).toBeVisible()
  await expect(page.getByRole('button', { name: /^Assign/ })).toHaveCount(0)
  await page.getByRole('link', { name: 'Stops' }).click()
  await expect(page.getByRole('table')).toBeVisible()
  await expect(page.getByRole('button', { name: /^Correct/ })).toHaveCount(0)

  // Hidden buttons are no protection, so ask the server directly.
  const answer = await page.request.post('/api/demo-line/ticks', { headers: { Authorization: header } })
  expect(answer.status()).toBe(403)
})

test('the tablet shows a stop that the machine reported', async ({ browser }) => {
  const engineer = await signIn(browser, 'engineer')
  const operator = await signIn(browser, 'operator')
  await operator.getByRole('combobox', { name: /^Line/ }).selectOption('Filling line 1')
  await engineer.getByRole('button', { name: 'Start the demo line' }).click()

  await expect(engineer.getByRole('group', { name: 'Filling line 1' }).getByText(/^Stopped/)).toBeVisible({ timeout: 45_000 })
  await operator.getByRole('button', { name: 'Add the reason' }).click({ timeout: 45_000 })
  await operator.getByRole('button', { name: 'Sensor fault' }).click()
  await operator.getByRole('button', { name: 'Running again' }).click()
  await expect(operator.getByText('Everything is sent')).toBeVisible()
  await expect(operator.getByRole('heading', { name: 'Filling line 1 is running' })).toBeVisible()
})

test('fits a phone, and a closed dialog gives the keyboard focus back', async ({ browser }) => {
  const page = await signIn(browser, 'engineer')
  await page.setViewportSize({ width: 390, height: 844 })
  await page.getByRole('link', { name: 'Causes', exact: true }).click()
  const assign = page.getByRole('button', { name: /^Assign/ }).first()
  await assign.click()
  await expect(page.getByRole('dialog')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog')).toBeHidden()
  await expect(assign).toBeFocused()

  for (const path of ['', 'causes', 'stops', 'follow-ups']) {
    await page.goto(`/#/${path}`)
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    if (path === '') await expect(page.getByRole('group', { name: 'Packing line 2' })).toBeVisible()
    if (path === 'stops') await expect(page.getByRole('table')).toBeVisible()
    expect(await page.evaluate(() => document.documentElement.scrollWidth - innerWidth), path).toBeLessThanOrEqual(0)
  }
})

test('a longer stop is drawn wider', async ({ browser }) => {
  const page = await signIn(browser, 'engineer')
  await page.getByRole('button', { name: 'Previous day' }).click()
  const blocks = await page.getByRole('group', { name: 'Filling line 1' }).getByRole('button').evaluateAll((all) =>
    all.map((block) => ({ width: block.getBoundingClientRect().width, minutes: Number(/(\d+)\smin$/.exec(block.ariaLabel ?? '')?.[1]) })))
  const longest = blocks.toSorted((a, b) => b.minutes - a.minutes)
  expect(longest.length).toBeGreaterThan(1)
  expect(longest[0]!.width).toBeGreaterThan(longest.at(-1)!.width)
})

test('nothing moves for people who turned animations off', async ({ browser }) => {
  const page = await signIn(browser, 'engineer')
  await expect(page.getByRole('group', { name: 'Filling line 1' })).toBeVisible()
  // A stopped belt has speed 0, but the browser still calls it running.
  const moving = () => page.evaluate(() => document.getAnimations().filter((each) => each.playState === 'running' && each.playbackRate !== 0).length)
  expect(await moving()).toBeGreaterThan(0)
  await page.emulateMedia({ reducedMotion: 'reduce' })
  await expect.poll(moving).toBe(0)
})

test('dark mode is a choice that the browser remembers', async ({ browser }) => {
  const page = await signIn(browser, 'engineer')
  const scheme = () => page.evaluate(() => getComputedStyle(document.documentElement).colorScheme)
  await page.emulateMedia({ colorScheme: 'dark' })
  expect(await scheme()).toBe('light')
  await page.getByRole('button', { name: 'Dark mode' }).click()
  expect(await scheme()).toBe('dark')
  await page.reload()
  await expect(page.getByRole('button', { name: 'Dark mode' })).toHaveAttribute('aria-pressed', 'true')
  expect(await scheme()).toBe('dark')
})
