// Captures screenshots of the main pages for visual review and for the README.
// Usage: BASE_URL=http://localhost:4173 node scripts/screenshots.mjs [outDir]
// Requires the backend running with demo data (STMS_DEMO_DATA=true).
import { chromium } from '@playwright/test';
import { mkdirSync } from 'node:fs';

const BASE = process.env.BASE_URL ?? 'http://localhost:4173';
const OUT = process.argv[2] ?? '../docs/screenshots';
const PASSWORD = 'Stms@2026';
mkdirSync(OUT, { recursive: true });

async function token(email) {
  const res = await fetch(`${BASE}/api/auth/login`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password: PASSWORD }) });
  if (!res.ok) throw new Error(`login ${email}: ${res.status}`);
  return (await res.json()).token;
}

async function ids() {
  const list = await (await fetch(`${BASE}/api/tournaments?size=50`)).json();
  const find = (n) => list.items.find((t) => t.name === n)?.id;
  const cup = find('Ain Shams 5-a-side Cup');
  const rounds = await (await fetch(`${BASE}/api/tournaments/${cup}/rounds`)).json();
  return { cup, league: find('Faculty Football League'), volley: find('Ain Shams Volleyball Open'), final: rounds[1].matches[0].id };
}

const browser = await chromium.launch({ executablePath: process.env.CHROME_PATH ?? '/usr/bin/google-chrome', args: ['--no-sandbox'] });
const { cup, league, volley, final } = await ids();

const shots = [
  // [file, path, user, viewport]
  ['01-home', '/', null, 'desktop'],
  ['02-browse', '/tournaments', null, 'desktop'],
  ['03-tournament-bracket', `/tournaments/${cup}`, null, 'desktop', 'Bracket'],
  ['04-league-standings', `/tournaments/${league}`, null, 'desktop', 'Standings'],
  ['05-login', '/login', null, 'desktop'],
  ['06-player-dashboard', '/dashboard', 'shahid@stms.demo', 'desktop'],
  ['07-team', '/teams', 'shahid@stms.demo', 'desktop'],
  ['08-notifications', '/notifications', 'shahid@stms.demo', 'desktop'],
  ['09-organizer-manage', `/organize/${cup}`, 'abdelrahman@stms.demo', 'desktop', 'Fixtures & schedule'],
  ['10-organizer-registrations', `/organize/${volley}`, 'abdelrahman@stms.demo', 'desktop'],
  ['11-new-tournament', '/organize/new', 'abdelrahman@stms.demo', 'desktop'],
  ['12-referee-match', `/matches/${final}`, 'ali@stms.demo', 'desktop'],
  ['13-admin-overview', '/admin', 'sally@stms.demo', 'desktop'],
  ['14-admin-roles', '/admin/roles', 'sally@stms.demo', 'desktop'],
  ['15-university', '/universities/1', 'abdelraouf@stms.demo', 'desktop'],
  ['16-reports', '/admin/reports', 'sally@stms.demo', 'desktop'],
  ['17-mobile-home', '/', null, 'mobile'],
  ['18-mobile-tournament', `/tournaments/${cup}`, null, 'mobile', 'Bracket'],
  ['19-mobile-dashboard', '/dashboard', 'shahid@stms.demo', 'mobile'],
  ['20-tablet-browse', '/tournaments', null, 'tablet'],
];
const viewports = { desktop: { width: 1440, height: 900 }, tablet: { width: 820, height: 1100 }, mobile: { width: 390, height: 844 } };
const tokens = {};

for (const [file, path, user, vp, tab] of shots) {
  const context = await browser.newContext({ viewport: viewports[vp], deviceScaleFactor: vp === 'mobile' ? 2 : 1 });
  if (user) {
    tokens[user] ??= await token(user);
    await context.addInitScript((t) => localStorage.setItem('stms.token', t), tokens[user]);
  }
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push(e.message));
  page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()); });
  await page.goto(BASE + path, { waitUntil: 'networkidle' });
  if (tab) {
    await page.getByRole('tab', { name: new RegExp(tab) }).click();
    await page.waitForLoadState('networkidle');
  }
  await page.waitForTimeout(300);
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  await page.screenshot({ path: `${OUT}/${file}.png`, fullPage: vp !== 'desktop' || file === '03-tournament-bracket' });
  console.log(`${file.padEnd(28)} ${vp.padEnd(8)} horizontal-overflow=${overflow}px ${errors.length ? 'ERRORS: ' + errors.join(' | ') : 'ok'}`);
  await context.close();
}
await browser.close();
