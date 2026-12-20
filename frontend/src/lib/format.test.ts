import { describe, expect, it } from 'vitest';
import { fmtDate, fmtDay, fmtTime, initials, parseDate, pluralize } from './format';

describe('format helpers', () => {
  it('parses ISO dates as local dates without time-zone shift', () => {
    const d = parseDate('2026-03-01');
    expect(d.getFullYear()).toBe(2026);
    expect(d.getMonth()).toBe(2);
    expect(d.getDate()).toBe(1);
  });

  it('formats dates, days and times for display', () => {
    expect(fmtDate('2026-03-10')).toBe('10 Mar 2026');
    expect(fmtDate(null)).toBe('—');
    expect(fmtDay('2026-12-18')).toBe('Fri 18 Dec');
    expect(fmtDay(null)).toBe('Not scheduled');
    expect(fmtTime('16:00:00')).toBe('16:00');
  });

  it('builds initials and plurals', () => {
    expect(initials('Shahid Karim')).toBe('SK');
    expect(initials('Omar')).toBe('O');
    expect(pluralize(1, 'team')).toBe('1 team');
    expect(pluralize(3, 'match', 'matches')).toBe('3 matches');
  });
});
