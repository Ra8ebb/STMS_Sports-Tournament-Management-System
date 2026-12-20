import type { MatchStatus, RegistrationView, TournamentStatus } from '../api/types';

const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const weekdays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

/** Parses a yyyy-mm-dd date as a local date (avoids time-zone shifts). */
export function parseDate(iso: string): Date {
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
  return new Date(y, m - 1, d);
}

export function fmtDate(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = parseDate(iso);
  return `${d.getDate()} ${months[d.getMonth()]} ${d.getFullYear()}`;
}

export function fmtDay(iso: string | null | undefined): string {
  if (!iso) return 'Not scheduled';
  const d = parseDate(iso);
  return `${weekdays[d.getDay()]} ${d.getDate()} ${months[d.getMonth()]}`;
}

export function dayParts(iso: string): { d: string; m: string } {
  const d = parseDate(iso);
  return { d: String(d.getDate()), m: months[d.getMonth()] };
}

export function fmtTime(t: string | null | undefined): string {
  return t ? t.slice(0, 5) : '';
}

export function fmtDateTime(iso: string | null | undefined): string {
  if (!iso) return '—';
  const [date, time] = iso.split('T');
  return `${fmtDate(date)}, ${fmtTime(time)}`;
}

export function todayIso(offsetDays = 0): string {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function initials(name: string): string {
  return name.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]!.toUpperCase()).join('');
}

export const roleLabel: Record<string, string> = {
  PLAYER: 'Player',
  TOURNAMENT_ORGANIZER: 'Tournament organizer',
  REFEREE: 'Referee',
  UNIVERSITY_ADMINISTRATOR: 'University administrator',
  SYSTEM_ADMINISTRATOR: 'System administrator',
};

export const formatLabel = { KNOCKOUT: 'Knockout', LEAGUE: 'League' } as const;

export const tournamentStatusLabel: Record<TournamentStatus, string> = {
  REGISTRATION_OPEN: 'Registration open',
  REGISTRATION_CLOSED: 'Registration closed',
  IN_PROGRESS: 'In progress',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
};

export const matchStatusLabel: Record<MatchStatus, string> = {
  SCHEDULED: 'Scheduled',
  IN_PROGRESS: 'Live',
  FINISHED: 'Finished',
  CANCELLED: 'Cancelled',
};

export const registrationStatusLabel: Record<RegistrationView['status'], string> = {
  PENDING: 'Pending',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
  WITHDRAWN: 'Withdrawn',
};

export function pluralize(n: number, word: string, plural = `${word}s`) {
  return `${n} ${n === 1 ? word : plural}`;
}
