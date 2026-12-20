import { expect, test } from '@playwright/test';

// Runs in the "mobile" project (Pixel 7 viewport): navigation drawer and no horizontal overflow.

for (const path of ['/', '/tournaments', '/login']) {
  test(`no horizontal overflow on ${path}`, async ({ page }) => {
    await page.goto(path);
    await page.waitForLoadState('networkidle');
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
    expect(overflow).toBeLessThanOrEqual(0);
  });
}

test('the navigation drawer opens and navigates', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'Open navigation' }).click();
  await page.getByLabel('Main navigation').getByRole('link', { name: 'Browse tournaments' }).click();
  await expect(page.getByRole('heading', { name: 'Tournaments' })).toBeVisible();
});
