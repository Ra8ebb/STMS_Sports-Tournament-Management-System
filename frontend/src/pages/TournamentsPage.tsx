import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { SearchX } from 'lucide-react';
import { qs } from '../api/client';
import type { Page, SportView, TournamentSummary, UniversityView } from '../api/types';
import { useApi } from '../hooks/useApi';
import { TournamentList } from '../components/sport';
import { Button, Empty, ErrorState, PageHeader, SelectField, TextField } from '../components/ui';

const PAGE_SIZE = 10;

/** Tournament discovery: search and filter by sport, location, date, university, format and status. */
export function TournamentsPage() {
  const [params, setParams] = useSearchParams();
  const [text, setText] = useState(params.get('q') ?? '');
  const sports = useApi<SportView[]>('/api/sports');
  const universities = useApi<UniversityView[]>('/api/universities');

  const filters = {
    q: params.get('q') ?? '', sport: params.get('sport') ?? '', university: params.get('university') ?? '',
    location: params.get('location') ?? '', date: params.get('date') ?? '', format: params.get('format') ?? '',
    status: params.get('status') ?? '', page: Number(params.get('page') ?? 0),
  };
  const list = useApi<Page<TournamentSummary>>(`/api/tournaments${qs({ ...filters, size: PAGE_SIZE })}`);

  useEffect(() => setText(params.get('q') ?? ''), [params]);

  const update = (key: string, value: string) => {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value); else next.delete(key);
    next.delete('page');
    setParams(next, { replace: true });
  };

  const active = Object.entries(filters).some(([k, v]) => k !== 'page' && v);
  const totalPages = list.data ? Math.max(1, Math.ceil(list.data.total / PAGE_SIZE)) : 1;

  return (
    <>
      <PageHeader title="Tournaments" description="Search competitions across universities and faculties. Open one to see its rules, teams, fixtures and results." />
      <section className="panel" aria-label="Filters" style={{ marginBottom: 'var(--s-5)' }}>
        <form className="filters" onSubmit={(e) => { e.preventDefault(); update('q', text.trim()); }}>
          <TextField className="search" label="Search" placeholder="Tournament name or description" value={text}
            onChange={(e) => setText(e.target.value)} onBlur={() => update('q', text.trim())} />
          <SelectField label="Sport" value={filters.sport} onChange={(e) => update('sport', e.target.value)}>
            <option value="">All sports</option>
            {sports.data?.map((s) => <option key={s.id} value={s.name}>{s.name}</option>)}
          </SelectField>
          <SelectField label="University" value={filters.university} onChange={(e) => update('university', e.target.value)}>
            <option value="">All universities</option>
            {universities.data?.map((u) => <option key={u.id} value={u.name}>{u.name}</option>)}
          </SelectField>
          <SelectField label="Format" value={filters.format} onChange={(e) => update('format', e.target.value)}>
            <option value="">Knockout and league</option>
            <option value="KNOCKOUT">Knockout</option>
            <option value="LEAGUE">League</option>
          </SelectField>
          <SelectField label="Status" value={filters.status} onChange={(e) => update('status', e.target.value)}>
            <option value="">Active and finished</option>
            <option value="OPEN">Registration open now</option>
            <option value="IN_PROGRESS">In progress</option>
            <option value="COMPLETED">Completed</option>
            <option value="CANCELLED">Cancelled</option>
            <option value="ALL">Everything</option>
          </SelectField>
          <TextField label="Location" placeholder="City or campus" defaultValue={filters.location}
            onBlur={(e) => update('location', e.target.value.trim())} onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); update('location', (e.target as HTMLInputElement).value.trim()); } }} />
          <TextField label="Still running on" type="date" value={filters.date} onChange={(e) => update('date', e.target.value)} />
          <div className="row" style={{ alignSelf: 'end' }}>
            <Button type="submit">Search</Button>
            {active && <Button variant="ghost" onClick={() => { setText(''); setParams(new URLSearchParams()); }}>Clear filters</Button>}
          </div>
        </form>
      </section>

      {list.error && <ErrorState error={list.error} onRetry={list.reload} />}
      {list.loading && !list.data && <div className="skeleton" style={{ height: 320 }} />}
      {list.data && (list.data.items.length ? (
        <>
          <p className="subtle" style={{ marginBottom: 'var(--s-3)' }} aria-live="polite">
            {list.data.total} tournament{list.data.total === 1 ? '' : 's'} found
          </p>
          <TournamentList items={list.data.items} />
          {totalPages > 1 && (
            <nav className="pagination" aria-label="Pages">
              <Button variant="secondary" size="sm" disabled={filters.page === 0} onClick={() => setParams((p) => { p.set('page', String(filters.page - 1)); return p; })}>Previous</Button>
              <span className="subtle">Page {filters.page + 1} of {totalPages}</span>
              <Button variant="secondary" size="sm" disabled={filters.page + 1 >= totalPages} onClick={() => setParams((p) => { p.set('page', String(filters.page + 1)); return p; })}>Next</Button>
            </nav>
          )}
        </>
      ) : (
        <div className="panel">
          <Empty icon={<SearchX />} title="No tournament matches these filters"
            action={<Button variant="secondary" onClick={() => setParams(new URLSearchParams())}>Show all tournaments</Button>}>
            Try another sport or university, or clear the date.
          </Empty>
        </div>
      ))}
    </>
  );
}
