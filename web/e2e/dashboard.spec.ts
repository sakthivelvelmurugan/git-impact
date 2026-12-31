import { test, expect } from '@playwright/test'
import AxeBuilder from '@axe-core/playwright'

const demoRevision = '7a03d6ef00a316e870d42a6caf102a190abb29f2'

test.beforeEach(async ({ request, page }) => {
  const snapshot = await (await request.get('/api/snapshot')).json()
  expect(snapshot.meta.revision, 'Import the demo first. Tests never replace a different checkout.').toBe(demoRevision)
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'Change impact' })).toBeVisible()
  await expect(page.getByText('80%', { exact: true })).toBeVisible()
})

test('matches the CLI, filters files and recomputes evidence for multiple inputs', async ({ page }) => {
  await expect(page.getByText('60%', { exact: true })).toBeVisible()
  await expect(page.locator('.evidence').first()).toContainText('Validate user IDs')
  await page.evaluate(() => document.fonts.ready)
  await page.screenshot({ path: 'test-results/dashboard.png', fullPage: true })
  await page.locator('.recommendation summary').last().press('Enter')
  await expect(page.locator('.evidence').last()).toContainText('Add user lookup')
  const filter = page.getByRole('searchbox')
  await filter.fill('no-such-file')
  await expect(page.getByText('No files match this search.')).toBeVisible()
  await filter.fill('service')
  await page.getByRole('button', { name: 'UserService.java', exact: true }).click()
  await expect(page.getByText('Ready to analyze')).toBeVisible()
  await page.getByRole('button', { name: 'Analyze impact' }).click()
  await expect(page.locator('.recommendation')).toHaveCount(1)
  await expect(page.locator('.recommendation')).toContainText('75%')
  await page.getByRole('button', { name: 'Clear', exact: true }).click()
  await expect(page.getByRole('button', { name: 'Analyze impact' })).toBeDisabled()
  await filter.fill('Preferences')
  await page.getByRole('button', { name: 'Preferences.java', exact: true }).click()
  await page.getByRole('button', { name: 'Analyze impact' }).click()
  await expect(page.getByText('No suggestions')).toBeVisible()
})

test('rejects unsafe imports and reloads the demo without duplicate commits', async ({ page }) => {
  await page.getByRole('button', { name: 'Import repository' }).click()
  const dialog = page.getByRole('dialog')
  await dialog.getByLabel('Repository directory').fill('..')
  await dialog.getByText('Import snapshot').click()
  await expect(dialog.getByRole('alert')).toBeVisible()
  await dialog.getByRole('button', { name: 'demo' }).click()
  await dialog.getByText('Import snapshot').click()
  await expect(dialog).toBeHidden()
  await expect(page.getByText('5 commits', { exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Refresh' }).click()
  await expect(page.getByText('80%', { exact: true })).toBeVisible()
  await page.getByText('View history').click()
  await expect(page.locator('.history details')).toHaveCount(5)
  await page.locator('.history summary').first().press('Enter')
  await expect(page.locator('.history details').first().locator('li')).toHaveText('UserController.java')
  await page.getByRole('button', { name: 'Impact report' }).click()
  await expect(page.getByText('80%', { exact: true })).toBeVisible()
})

test('completing a refresh keeps the history view selected', async ({ page }) => {
  let resume!: () => void
  const pending = new Promise<void>(resolve => { resume = resolve })
  await page.route('**/api/import', async route => {
    await pending
    await route.continue()
  })
  const refresh = page.getByRole('button', { name: 'Refresh' })
  await refresh.click()
  await expect(refresh).toBeDisabled()
  try {
    await page.getByRole('button', { name: 'View history' }).click()
    await expect(page.getByRole('heading', { name: 'Commit history' })).toBeVisible()
  } finally { resume() }
  await expect(refresh).toBeEnabled()
  await expect(page.getByRole('heading', { name: 'Commit history' })).toBeVisible()
  await expect(page.locator('.history details')).toHaveCount(5)
  await refresh.click()
  await expect(refresh).toBeEnabled()
  await expect(page.locator('.history details')).toHaveCount(5)
})

test('narrow-screen layout keeps report and history reachable', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 812 })
  await expect(page.locator('body')).toBeVisible()
  const refresh = page.getByRole('button', { name: 'Refresh' })
  expect(await refresh.evaluate(button => button.scrollWidth <= button.clientWidth)).toBe(true)
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
  await page.screenshot({ path: 'test-results/mobile.png', fullPage: true })
  await page.getByRole('button', { name: 'Commit history' }).click()
  await expect(page.locator('.history summary')).toHaveCount(5)
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(375)
})

test('paginates the indexed history and rejects invalid impact input', async ({ request }) => {
  const commits = await request.get('/api/commits?offset=1&limit=2')
  expect((await commits.json()).map((entry: { subject: string }) => entry.subject))
    .toEqual(['Validate user IDs', 'Add user preferences'])
  const files = await request.get('/api/files?q=test')
  expect(await files.json()).toEqual([{ path: 'UserControllerTest.java' }])
  const response = await request.post('/api/impact', { data: { paths: [] } })
  expect(response.status()).toBe(400)
})

test('bounds history pages and preserves the snapshot on malformed input', async ({ request }) => {
  const before = await (await request.get('/api/snapshot')).json()
  for (const query of ['offset=-1', 'limit=0', 'limit=201', 'limit=invalid']) {
    expect((await request.get('/api/commits?' + query)).status()).toBe(400)
  }
  const commits = await request.get('/api/commits?limit=200')
  expect((await commits.json())[1].paths).toEqual([
    'UserController.java', 'UserControllerTest.java', 'UserService.java'
  ])
  expect(await (await request.get('/api/commits?offset=5')).json()).toEqual([])
  for (const route of ['impact', 'import']) {
    const response = await request.post('/api/' + route, {
      headers: { 'Content-Type': 'application/json' }, data: 'null'
    })
    expect(response.status()).toBe(400)
  }
  for (const path of ['..', 'demo/.git', 'missing', 'demo\u0000invalid']) {
    const rejected = await request.post('/api/import', { data: { path } })
    expect(rejected.status()).toBe(400)
    expect((await rejected.json()).error).not.toContain('\u0000')
  }
  const invalidRevision = await request.post('/api/import', { data: { path: 'demo', revision: 'f'.repeat(40) } })
  expect(invalidRevision.status()).toBe(422)
  expect(await (await request.get('/api/snapshot')).json()).toEqual(before)
})

test('returns the ordered CLI evidence and excludes all selected files', async ({ request }) => {
  const controller = 'UserController.java'
  const service = 'UserService.java'
  const impact = async (paths: string[]) => {
    const response = await request.post('/api/impact', { data: { paths } })
    expect(response.ok()).toBe(true)
    return (await response.json()).suggestions
  }
  const results = await impact([controller])
  expect(results).toHaveLength(2)
  expect(results[0]).toMatchObject({ path: service, triggeredBy: controller, together: 4, observations: 5 })
  expect(results[0].evidence.map((c: { id: string }) => c.id.slice(0, 12)))
    .toEqual(['d557d25b2f69', 'df7d1e073bbf', '498b2c44454c'])
  expect(results[1]).toMatchObject({ path: 'UserControllerTest.java', likelyTest: true, together: 3, observations: 5 })
  const both = await impact([controller, service])
  expect(both).toHaveLength(1)
  expect(both[0]).toMatchObject({ path: 'UserControllerTest.java', triggeredBy: service, together: 3, observations: 4 })
})

test('keyboard focus and automated accessibility checks cover the report and import dialog', async ({ page }) => {
  const checkAccessibility = async () => {
    const results = await new AxeBuilder({ page })
      .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze()
    expect(results.violations.map(({ id, nodes }) =>
      [id, nodes.map(node => [node.target, node.failureSummary])])).toEqual([])
  }
  await expect(page.locator('.file')).toHaveCount(5)
  await checkAccessibility()
  const open = page.getByRole('button', { name: 'Import repository' })
  await open.focus()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('button', { name: 'Close dialog' })).toBeFocused()
  await checkAccessibility()
  await page.keyboard.press('Escape')
  await expect(open).toBeFocused()
  await page.getByRole('button', { name: 'Commit history' }).click()
  await expect(page.locator('.history details')).toHaveCount(5)
  await checkAccessibility()
})

test('imports pinned Gson, searches source paths and pages through real commits', async ({ request, page }) => {
  test.skip(process.env.GITIMPACT_TEST_GSON !== '1', 'Requires local benchmark checkout and demo')
  test.setTimeout(120000)
  await page.getByRole('searchbox').fill('controller')
  await page.getByRole('button', { name: 'Import repository' }).click()
  const dialog = page.getByRole('dialog')
  await dialog.getByRole('button', { name: 'gson', exact: true }).click()
  try {
    await dialog.getByText('Import snapshot').click()
    await expect(dialog).toBeHidden({ timeout: 60000 })
    await expect(page.getByText('880 commits', { exact: true })).toBeVisible()
    await expect(page.getByRole('searchbox')).toHaveValue('')
    await page.getByRole('searchbox').fill('/Gson.java')
    await page.getByRole('button', { name: 'gson/src/main/java/com/google/gson/Gson.java', exact: true }).click()
    await page.getByRole('button', { name: 'Analyze impact' }).click()
    await expect(page.locator('.recommendation').first()).toContainText('19 of 56')
    await expect(page.locator('.recommendation').nth(1)).toContainText('16 of 56')
    await page.getByRole('button', { name: 'Commit history' }).click()
    await expect(page.locator('.history details')).toHaveCount(10)
    const first = await page.locator('.history code').first().innerText()
    await page.getByRole('button', { name: 'Next page' }).click()
    await expect(page.locator('.history code').first()).not.toHaveText(first)
    await expect(page.locator('.pager')).toContainText('11–20 of 880')
    await page.getByRole('button', { name: 'Previous page' }).click()
    await expect(page.locator('.history code').first()).toHaveText(first)
  } finally {
    const restored = await request.post('/api/import', { data: { path: 'demo' } })
    expect((await restored.json()).revision).toBe(demoRevision)
  }
})
