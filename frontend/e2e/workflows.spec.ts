import { expect, test } from '@playwright/test';
import { login, logout, PASSWORD, unique } from './helpers';

// Browser end-to-end tests of the main use cases, on the demo data set.

test('guest browses, filters and opens a knockout bracket', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: /Every faculty match/ })).toBeVisible();
  await page.getByLabel('Main navigation').getByRole('link', { name: 'Browse tournaments' }).click();
  await page.getByLabel('Sport').selectOption('Football 5-a-side');
  await expect(page.getByText(/tournaments? found/)).toBeVisible();
  await expect(page.getByRole('link', { name: /Ain Shams 5-a-side Cup/ })).toBeVisible();
  await expect(page.getByRole('link', { name: /Volleyball Open/ })).toHaveCount(0);

  await page.getByRole('link', { name: /Ain Shams 5-a-side Cup/ }).click();
  await page.getByRole('tab', { name: /Bracket/ }).click();
  const bracket = page.getByRole('list', { name: 'Knockout bracket' });
  await expect(bracket.locator('h4', { hasText: 'Semi-final' })).toBeVisible();
  await expect(bracket.locator('h4', { hasText: /^Final/ })).toBeVisible();
  await expect(bracket.getByText('Engineering Eagles').first()).toBeVisible();
});

test('a new player signs up, gets affiliated, registers for a tournament and withdraws', async ({ page }) => {
  const email = `${unique('student')}@test.io`;
  // UC Create Account
  await page.goto('/register');
  await page.getByLabel('Full name').fill('Nour Hamdy');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill('Football2026');
  await page.getByLabel('Confirm password').fill('Football2026');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: 'Hello, Nour' })).toBeVisible();
  await expect(page.getByText(/not yet linked to a faculty/)).toBeVisible();

  // Exception: not eligible before affiliation
  await page.goto('/tournaments?q=Volleyball');
  await page.getByRole('link', { name: /Ain Shams Volleyball Open/ }).click();
  await page.getByRole('button', { name: 'Register individually' }).click();
  await expect(page.getByRole('alert').filter({ hasText: 'not eligible' })).toBeVisible();

  // University administrator affiliates the player (UC Manage Affiliated Participants)
  await logout(page);
  await login(page, 'abdelraouf@stms.demo');
  await page.getByLabel('Main navigation').getByRole('link', { name: 'My university' }).click();
  await page.getByLabel("Participant's email").fill(email);
  await page.getByLabel('Faculty', { exact: true }).selectOption({ label: 'Faculty of Science' });
  await page.getByRole('button', { name: 'Affiliate participant' }).click();
  await expect(page.getByText('Participant affiliated and notified.')).toBeVisible();

  // The player registers individually (UC Register Individually) and is notified
  await logout(page);
  await login(page, email, 'Football2026');
  await page.goto('/tournaments?q=Volleyball');
  await page.getByRole('link', { name: /Ain Shams Volleyball Open/ }).click();
  await page.getByRole('button', { name: 'Register individually' }).click();
  await expect(page.getByText('You are registered in this tournament.')).toBeVisible();
  await page.getByRole('link', { name: /Notifications/ }).first().click();
  await expect(page.getByText('Registration received for "Ain Shams Volleyball Open".')).toBeVisible();

  // Exception 13: withdraw while registration is open
  await page.goto('/registrations');
  await page.getByRole('button', { name: 'Withdraw' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Withdraw' }).click();
  await expect(page.getByText('Registration withdrawn.')).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Withdrawn' })).toBeVisible();
});

test('a captain creates a team and invites a player who accepts', async ({ page }) => {
  await login(page, 'omar@stms.demo');
  await page.goto('/teams');
  await page.getByRole('button', { name: 'Create team' }).first().click();
  const teamName = unique('Doubles ');
  await page.getByLabel('Team name').fill(teamName);
  await page.getByLabel('Sport').selectOption({ label: 'Tennis Doubles (2 per team)' });
  await page.getByRole('dialog').getByRole('button', { name: 'Create team' }).click();
  await expect(page.getByRole('heading', { name: teamName })).toBeVisible();
  await page.getByLabel("Player's email").fill('nada@stms.demo');
  await page.getByRole('button', { name: 'Send invitation' }).click();
  await expect(page.getByText('Invitation sent.')).toBeVisible();

  await logout(page);
  await login(page, 'nada@stms.demo');
  await page.goto('/teams');
  await page.getByRole('tab', { name: /Invitations/ }).click();
  await page.getByRole('button', { name: 'Accept' }).first().click();
  await expect(page.getByText(`You joined ${teamName}.`)).toBeVisible();
  await page.getByRole('tab', { name: /My teams/ }).click();
  await expect(page.getByRole('link', { name: teamName })).toBeVisible();
});

test('an organizer gets validation feedback and creates a league', async ({ page }) => {
  await login(page, 'abdelrahman@stms.demo');
  await page.goto('/organize/new');
  const name = unique('Spring Basketball League ');
  await page.getByLabel('Name', { exact: true }).fill(name);
  await page.getByLabel('Sport').selectOption({ label: 'Basketball (5 per team)' });
  await page.getByLabel('Format').selectOption('LEAGUE');
  await page.getByLabel('Host university').selectOption({ label: 'Ain Shams University' });
  await page.getByLabel('Tournament rules').fill('FIBA rules.');
  // invalid: closes before it opens
  await page.getByLabel('Registration closes').fill('2020-01-01');
  await page.getByRole('button', { name: 'Create tournament' }).click();
  await expect(page.getByText('Registration must close on or after the day it opens.')).toBeVisible();

  const future = new Date(Date.now() + 10 * 86400000).toISOString().slice(0, 10);
  await page.getByLabel('Registration closes').fill(future);
  await page.getByRole('button', { name: 'Create tournament' }).click();
  await expect(page.getByText('Tournament created.', { exact: false })).toBeVisible();
  await expect(page.getByRole('heading', { name })).toBeVisible();
  await page.getByRole('tab', { name: /Venues/ }).click();
  await page.getByLabel('Add a venue').selectOption({ label: 'Commerce Court – Abbassia Campus, Cairo' });
  await page.getByRole('button', { name: 'Add venue' }).click();
  await expect(page.getByText('Venue assigned.')).toBeVisible();

  await page.goto('/tournaments');
  await expect(page.getByRole('link', { name: new RegExp(name) })).toBeVisible();
});

test('the referee plays the final; the champion is set and the bracket updates', async ({ page }) => {
  await login(page, 'ali@stms.demo');
  await page.getByLabel('Main navigation').getByRole('link', { name: 'Assigned matches' }).click();
  await page.getByRole('link', { name: 'Open' }).first().click();
  await expect(page.getByText('You officiate this match')).toBeVisible();
  await expect(page.getByText('Final', { exact: true }).first()).toBeVisible();
  await expect(page.getByRole('button', { name: 'Cancel match' })).toHaveCount(0); // knockout matches cannot be cancelled

  await page.getByRole('button', { name: 'Start match' }).click();
  await expect(page.getByText('Match started.')).toBeVisible();
  await page.getByRole('button', { name: 'Finish match' }).click();
  await expect(page.getByText('Match finished.', { exact: false })).toBeVisible();

  const inputs = page.getByRole('textbox');
  await inputs.nth(1).fill('1');
  await inputs.nth(2).fill('1');
  await expect(page.getByText('A knockout match needs a winner.', { exact: false })).toBeVisible();
  await inputs.nth(1).fill('2');
  await page.getByRole('button', { name: 'Submit result' }).click();
  await expect(page.getByText('Result recorded.', { exact: false })).toBeVisible();

  await page.getByRole('link', { name: 'Ain Shams 5-a-side Cup' }).click();
  await expect(page.getByText('Completed').first()).toBeVisible();
  await expect(page.locator('.t-cta .b-champion .who')).not.toBeEmpty();
});

test('the administrator generates a PDF report', async ({ page }) => {
  await login(page, 'sally@stms.demo');
  await page.getByLabel('Main navigation').getByRole('link', { name: 'Reports' }).click();
  await page.getByLabel('Title').fill('E2E participation report');
  await page.getByLabel(/Ain Shams 5-a-side Cup/).check();
  await page.getByRole('button', { name: 'Generate report' }).click();
  await expect(page.getByRole('dialog', { name: 'E2E participation report' })).toContainText('Tournament: Ain Shams 5-a-side Cup');
  const download = page.waitForEvent('download');
  await page.getByRole('dialog').getByRole('button', { name: 'Download PDF' }).click();
  expect((await download).suggestedFilename()).toMatch(/^stms-report-\d+\.pdf$/);
});

test('a player cannot open administration pages', async ({ page }) => {
  await login(page, 'shahid@stms.demo');
  await page.goto('/admin/users');
  await expect(page.getByText("You don't have access to this page")).toBeVisible();
  await expect(page.getByRole('link', { name: 'Users' })).toHaveCount(0);
});

test('wrong password and suspended accounts are rejected', async ({ page }) => {
  await page.goto('/login');
  await page.getByLabel('Email').fill('shahid@stms.demo');
  await page.getByLabel('Password', { exact: true }).fill('not-the-password1');
  await page.getByRole('button', { name: 'Log in' }).click();
  await expect(page.getByRole('alert')).toHaveText('Invalid email or password.');

  await login(page, 'sally@stms.demo');
  await page.goto('/admin/users');
  await page.getByLabel('Search by name or email').fill('tamer');
  await page.getByRole('button', { name: 'Search' }).click();
  await page.getByRole('button', { name: 'Suspend' }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Suspend account' }).click();
  await expect(page.getByText('Account suspended.')).toBeVisible();
  await logout(page);
  await page.goto('/login');
  await page.getByLabel('Email').fill('tamer.lamei@stms.demo');
  await page.getByLabel('Password', { exact: true }).fill(PASSWORD);
  await page.getByRole('button', { name: 'Log in' }).click();
  await expect(page.getByRole('alert')).toContainText('suspended');
});
