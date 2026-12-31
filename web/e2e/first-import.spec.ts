import { test, expect } from '@playwright/test'

// Run separately on a new database. Never clear a user's snapshot to prepare a test.
if (process.env.GITIMPACT_TEST_EMPTY === '1') {
  test('fresh database explains missing history and supports a keyboard-only first import', async ({ request, page }) => {
    const snapshot = await (await request.get('/api/snapshot')).json()
    expect(snapshot.meta).toEqual({})
    expect(snapshot.files).toBe(0)
    expect(snapshot.commits).toBe(0)
    const impact = await request.post('/api/impact', { data: { paths: ['UserController.java'] } })
    expect(impact.status()).toBe(400)
    expect((await impact.json()).error).toMatch(/Import a repository/)
    await page.goto('/')
    await expect(page.getByText('Import your first checkout')).toBeVisible()
    await page.getByRole('button', { name: 'Choose repository' }).press('Enter')
    const dialog = page.getByRole('dialog')
    await expect(dialog).toBeVisible()
    const directory = dialog.getByLabel('Repository directory')
    await directory.fill('demo')
    await directory.press('Enter')
    await expect(dialog).toBeHidden()
    await expect(page.getByText('80%', { exact: true })).toBeVisible()
    await page.locator('.recommendation summary').last().press('Enter')
    await expect(page.locator('.evidence').last()).toContainText('Add user lookup')
  })
}
