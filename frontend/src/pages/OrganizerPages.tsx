import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Ban, CalendarPlus, CheckCheck, Lock, Megaphone, Pencil, Plus, Shuffle, Swords, Unlock, Whistle } from 'lucide-react';
import { api } from '../api/client';
import type { FormationResult, MatchView, RegistrationView, RoundView, SportView, TournamentDetail, TournamentSummary, UniversityView, VenueView } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useAction } from '../hooks/useAction';
import { useApi } from '../hooks/useApi';
import { Dialog, useFeedback } from '../components/Feedback';
import { MatchRow, RegistrationStatusBadge, TournamentList, TournamentStatusBadge } from '../components/sport';
import { Badge, Button, Checkbox, Empty, ErrorState, Loading, Notice, PageHeader, Panel, SelectField, Tabs, TextArea, TextField } from '../components/ui';
import { fmtDate, todayIso } from '../lib/format';

// ------------------------------------------------------------------ managed tournaments
export function ManageTournamentsPage() {
  const list = useApi<TournamentSummary[]>('/api/tournaments/managed');
  const { can } = useAuth();
  return (
    <>
      <PageHeader title="Run tournaments" description="Tournaments you organize. Open one to review registrations, form teams, generate fixtures and schedule matches."
        actions={can('CREATE_TOURNAMENT') && <Link className="btn btn-primary" to="/organize/new"><Plus aria-hidden />New tournament</Link>} />
      {list.error && <ErrorState error={list.error} onRetry={list.reload} />}
      {list.loading ? <Loading /> : list.data?.length ? <TournamentList items={list.data} to={(t) => `/organize/${t.id}`} />
        : <div className="panel"><Empty title="You haven't created a tournament yet" action={<Link className="btn btn-primary" to="/organize/new">Create a tournament</Link>}>Set the sport, format, dates and capacity; players can register as soon as it opens.</Empty></div>}
    </>
  );
}

// ------------------------------------------------------------------ create / edit
interface FormState {
  name: string; description: string; format: 'KNOCKOUT' | 'LEAGUE'; sportId: string; universityId: string; facultyId: string;
  registrationOpenDate: string; registrationCloseDate: string; startDate: string; endDate: string; rules: string;
  maxParticipants: string; allowsOpenPlaces: boolean; pointsForWin: string; pointsForDraw: string; pointsForLoss: string;
}

export function TournamentFormPage() {
  const { id } = useParams();
  const editing = !!id;
  const navigate = useNavigate();
  const sports = useApi<SportView[]>('/api/sports');
  const universities = useApi<UniversityView[]>('/api/universities');
  const existing = useApi<TournamentDetail>(editing ? `/api/tournaments/${id}` : null);
  const { run, busy, fieldErrors } = useAction();
  const [error, setError] = useState<string | null>(null);
  const [f, setF] = useState<FormState>({
    name: '', description: '', format: 'KNOCKOUT', sportId: '', universityId: '', facultyId: '',
    registrationOpenDate: todayIso(), registrationCloseDate: todayIso(14), startDate: todayIso(16), endDate: todayIso(30),
    rules: '', maxParticipants: '8', allowsOpenPlaces: true, pointsForWin: '3', pointsForDraw: '1', pointsForLoss: '0',
  });

  useEffect(() => {
    const d = existing.data;
    if (!d) return;
    const t = d.summary;
    setF({
      name: t.name, description: t.description, format: t.format, sportId: String(t.sport.id), universityId: String(t.hostUniversity.id),
      facultyId: t.faculty ? String(t.faculty.id) : '', registrationOpenDate: t.registrationOpenDate, registrationCloseDate: t.registrationCloseDate,
      startDate: t.startDate, endDate: t.endDate, rules: d.rules, maxParticipants: String(t.maxParticipants), allowsOpenPlaces: t.allowsOpenPlaces,
      pointsForWin: String(d.points?.win ?? 3), pointsForDraw: String(d.points?.draw ?? 1), pointsForLoss: String(d.points?.loss ?? 0),
    });
  }, [existing.data]);

  const set = <K extends keyof FormState>(k: K, v: FormState[K]) => setF((s) => ({ ...s, [k]: v }));
  const uni = universities.data?.find((u) => String(u.id) === f.universityId);

  const clientCheck = (): string | null => {
    if (!f.name.trim() || !f.sportId || !f.universityId || !f.rules.trim()) return 'Fill in the name, sport, host university and rules.';
    if (f.registrationCloseDate < f.registrationOpenDate) return 'Registration must close on or after the day it opens.';
    if (f.startDate < f.registrationCloseDate) return 'The tournament must start on or after the registration closing date.';
    if (f.endDate < f.startDate) return 'The end date must be on or after the start date.';
    const max = Number(f.maxParticipants);
    if (!Number.isInteger(max) || max < 2 || max > 128) return 'Maximum participants must be between 2 and 128.';
    return null;
  };

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    const problem = clientCheck();
    setError(problem);
    if (problem) return;
    const body = {
      ...f, sportId: Number(f.sportId), universityId: Number(f.universityId), facultyId: f.facultyId ? Number(f.facultyId) : null,
      maxParticipants: Number(f.maxParticipants),
      ...(f.format === 'LEAGUE' ? { pointsForWin: Number(f.pointsForWin), pointsForDraw: Number(f.pointsForDraw), pointsForLoss: Number(f.pointsForLoss) } : { pointsForWin: null, pointsForDraw: null, pointsForLoss: null }),
    };
    const r = await run('save', () => (editing ? api.put<TournamentDetail>(`/api/tournaments/${id}`, body) : api.post<TournamentDetail>('/api/tournaments', body)),
      editing ? 'Tournament updated.' : 'Tournament created. Registration opens on the date you set.');
    if (r.ok && r.data) navigate(`/organize/${r.data.summary.id}`);
  };

  if (editing && existing.loading) return <Loading />;
  const locked = editing;

  return (
    <>
      <PageHeader back={{ to: editing ? `/organize/${id}` : '/organize', label: editing ? 'Back to tournament' : 'Run tournaments' }}
        title={editing ? 'Edit tournament' : 'New tournament'} description="The system validates the dates, capacity and host before saving." />
      <form onSubmit={submit} className="stack-lg" noValidate>
        {error && <Notice tone="error">{error}</Notice>}
        <Panel title="Competition">
          <div className="form-grid">
            <TextField className="span-2" label="Name" value={f.name} onChange={(e) => set('name', e.target.value)} maxLength={150} error={fieldErrors.name} />
            <TextArea className="span-2" label="Description" value={f.description} onChange={(e) => set('description', e.target.value)} maxLength={2000} />
            <SelectField label="Sport" value={f.sportId} disabled={locked} onChange={(e) => set('sportId', e.target.value)}>
              <option value="">Choose a sport</option>
              {sports.data?.map((s) => <option key={s.id} value={s.id}>{s.name} ({s.teamSize} per team)</option>)}
            </SelectField>
            <SelectField label="Format" value={f.format} disabled={locked} onChange={(e) => set('format', e.target.value as FormState['format'])}
              hint={f.format === 'KNOCKOUT' ? 'Single elimination: the loser of each match is out.' : 'Round robin: every team meets every other team once.'}>
              <option value="KNOCKOUT">Knockout</option>
              <option value="LEAGUE">League</option>
            </SelectField>
            <SelectField label="Host university" value={f.universityId} disabled={locked} onChange={(e) => { set('universityId', e.target.value); set('facultyId', ''); }}>
              <option value="">Choose a university</option>
              {universities.data?.map((u) => <option key={u.id} value={u.id}>{u.name}</option>)}
            </SelectField>
            <SelectField label="Limited to faculty" value={f.facultyId} disabled={locked || !uni} onChange={(e) => set('facultyId', e.target.value)} hint="Leave empty to open it to every faculty of the host university.">
              <option value="">All faculties</option>
              {uni?.faculties.map((fc) => <option key={fc.id} value={fc.id}>{fc.name}</option>)}
            </SelectField>
            {locked && <p className="subtle span-2">Sport, format, host and faculty can't change after creation.</p>}
          </div>
        </Panel>
        <Panel title="Dates and capacity">
          <div className="form-grid">
            <TextField label="Registration opens" type="date" value={f.registrationOpenDate} onChange={(e) => set('registrationOpenDate', e.target.value)} />
            <TextField label="Registration closes" type="date" value={f.registrationCloseDate} onChange={(e) => set('registrationCloseDate', e.target.value)} />
            <TextField label="First match day" type="date" value={f.startDate} onChange={(e) => set('startDate', e.target.value)} />
            <TextField label="Last match day" type="date" value={f.endDate} onChange={(e) => set('endDate', e.target.value)} />
            <TextField label="Maximum participants" type="number" min={2} max={128} value={f.maxParticipants} onChange={(e) => set('maxParticipants', e.target.value)}
              hint="Number of teams (players for singles sports). Individual registrants fill places in groups of the team size." />
            <div className="field" style={{ justifyContent: 'center' }}>
              <Checkbox label="Allow teams with open places (partial teams)" checked={f.allowsOpenPlaces} onChange={(e) => set('allowsOpenPlaces', e.target.checked)} />
            </div>
            {f.format === 'LEAGUE' && (
              <div className="span-2 grid-3">
                <TextField label="Points for a win" type="number" min={0} max={10} value={f.pointsForWin} onChange={(e) => set('pointsForWin', e.target.value)} />
                <TextField label="Points for a draw" type="number" min={0} max={10} value={f.pointsForDraw} onChange={(e) => set('pointsForDraw', e.target.value)} />
                <TextField label="Points for a loss" type="number" min={0} max={10} value={f.pointsForLoss} onChange={(e) => set('pointsForLoss', e.target.value)} />
              </div>
            )}
          </div>
        </Panel>
        <Panel title="Rules">
          <TextArea label="Tournament rules" value={f.rules} onChange={(e) => set('rules', e.target.value)} maxLength={4000} rows={6} hint="Match length, tie-breakers, eligibility notes." />
        </Panel>
        <div className="form-actions">
          <Link className="btn btn-secondary" to={editing ? `/organize/${id}` : '/organize'}>Cancel</Link>
          <Button type="submit" busy={busy === 'save'}>{editing ? 'Save changes' : 'Create tournament'}</Button>
        </div>
      </form>
    </>
  );
}

// ------------------------------------------------------------------ tournament control room
type MTab = 'registrations' | 'formation' | 'venues' | 'fixtures' | 'settings';

export function ManageTournamentPage() {
  const { id } = useParams();
  const detail = useApi<TournamentDetail>(`/api/tournaments/${id}`);
  const regs = useApi<RegistrationView[]>(`/api/tournaments/${id}/registrations`);
  const [tab, setTab] = useState<MTab>('registrations');
  const { run, busy } = useAction();
  const feedback = useFeedback();

  if (detail.loading && !detail.data) return <Loading />;
  if (detail.error) return <ErrorState error={detail.error} onRetry={detail.reload} />;
  if (!detail.data) return null;
  const d = detail.data;
  const t = d.summary;
  if (!d.viewer.canManage) return <Notice tone="error">Only the organizer of this tournament can manage it.</Notice>;
  const reload = () => { detail.reload(); regs.reload(); };
  const editable = (t.status === 'REGISTRATION_OPEN' || t.status === 'REGISTRATION_CLOSED') && !d.hasFixtures;

  const statusAction = async (path: string, text: string) => {
    if ((await run(path, () => api.post(`/api/tournaments/${t.id}/${path}`), text)).ok) reload();
  };

  return (
    <>
      <PageHeader back={{ to: '/organize', label: 'Run tournaments' }} title={t.name}
        description={<span className="row" style={{ gap: 8 }}><TournamentStatusBadge t={t} /> {t.sport.name} · {t.format === 'KNOCKOUT' ? 'Knockout' : 'League'} · {t.placesUsed} of {t.maxParticipants} places</span>}
        actions={<>
          <Link className="btn btn-secondary" to={`/tournaments/${t.id}`}>Public page</Link>
          {t.status === 'REGISTRATION_OPEN' && !d.hasFixtures && <Button variant="secondary" icon={<Lock />} busy={busy === 'close-registration'} onClick={() => statusAction('close-registration', 'Registration closed. Registered players have been notified.')}>Close registration</Button>}
          {t.status === 'REGISTRATION_CLOSED' && !d.hasFixtures && <Button variant="secondary" icon={<Unlock />} busy={busy === 'reopen-registration'} onClick={() => statusAction('reopen-registration', 'Registration reopened.')}>Reopen registration</Button>}
        </>} />

      <Tabs label="Management sections" value={tab} onChange={setTab} tabs={[
        { id: 'registrations', label: 'Registrations', count: d.pendingRegistrations || undefined },
        { id: 'formation', label: 'Team formation' },
        { id: 'venues', label: 'Venues', count: d.venues.length },
        { id: 'fixtures', label: 'Fixtures & schedule' },
        { id: 'settings', label: 'Settings' },
      ]} />

      {tab === 'registrations' && <RegistrationsTab t={t} regs={regs} onChange={reload} canDecide={!d.hasFixtures && t.status !== 'CANCELLED'} />}
      {tab === 'formation' && <FormationTab d={d} onChange={reload} />}
      {tab === 'venues' && <VenuesTab d={d} onChange={reload} />}
      {tab === 'fixtures' && <FixturesTab d={d} onChange={reload} />}
      {tab === 'settings' && (
        <div className="grid-2" style={{ alignItems: 'start' }}>
          <Panel title="Details">
            <dl className="kv" style={{ marginBottom: 'var(--s-4)' }}>
              <dt>Registration</dt><dd>{fmtDate(t.registrationOpenDate)} – {fmtDate(t.registrationCloseDate)}</dd>
              <dt>Played</dt><dd>{fmtDate(t.startDate)} – {fmtDate(t.endDate)}</dd>
              <dt>Host</dt><dd>{t.hostUniversity.name}{t.faculty ? `, ${t.faculty.name}` : ''}</dd>
            </dl>
            {editable ? <Link className="btn btn-secondary" to={`/organize/${t.id}/edit`}><Pencil aria-hidden />Edit details</Link>
              : <p className="subtle">Details are locked once fixtures are generated.</p>}
          </Panel>
          <AnnouncePanel tournamentId={t.id} />
          {t.status !== 'COMPLETED' && t.status !== 'CANCELLED' && (
            <Panel title="Cancel tournament">
              <p className="muted" style={{ marginBottom: 'var(--s-3)' }}>Registered teams and players are notified, and the tournament is removed from the open list.</p>
              <Button variant="danger" icon={<Ban />} busy={busy === 'cancel'} onClick={async () => {
                if (await feedback.confirm({ title: `Cancel ${t.name}?`, message: 'This cannot be undone. Everyone registered is notified.', confirmLabel: 'Cancel tournament', danger: true })) statusAction('cancel', 'Tournament cancelled.');
              }}>Cancel tournament</Button>
            </Panel>
          )}
        </div>
      )}
    </>
  );
}

function RegistrationsTab({ t, regs, onChange, canDecide }: { t: TournamentSummary; regs: ReturnType<typeof useApi<RegistrationView[]>>; onChange: () => void; canDecide: boolean }) {
  const { run, busy } = useAction();
  const [filter, setFilter] = useState<'active' | 'all'>('active');
  const list = (regs.data ?? []).filter((r) => filter === 'all' || r.status === 'PENDING' || r.status === 'APPROVED');
  const pending = (regs.data ?? []).filter((r) => r.status === 'PENDING').length;
  const act = async (r: RegistrationView, action: 'approve' | 'reject') => {
    if ((await run(`${action}${r.id}`, () => api.post(`/api/registrations/${r.id}/${action}`), action === 'approve' ? 'Registration approved.' : 'Registration rejected.')).ok) onChange();
  };
  return (
    <Panel flush title={<div className="row"><h2>Registrations</h2><SelectField label="Show" className="sr-label" value={filter} onChange={(e) => setFilter(e.target.value as 'active' | 'all')}><option value="active">Pending and approved</option><option value="all">All, including rejected and withdrawn</option></SelectField></div>}
      actions={canDecide && pending > 0 && <Button icon={<CheckCheck />} busy={busy === 'all'} onClick={async () => { if ((await run('all', () => api.post(`/api/tournaments/${t.id}/registrations/approve-all`), `${pending} registration(s) approved.`)).ok) onChange(); }}>Approve all pending ({pending})</Button>}>
      {regs.loading ? <Loading /> : list.length ? (
        <div className="table-wrap">
          <table className="table responsive">
            <thead><tr><th>Participant</th><th>Type</th><th>Registered</th><th>Status</th><th /></tr></thead>
            <tbody>
              {list.map((r) => (
                <tr key={r.id}>
                  <td data-label="Participant">
                    <strong>{r.type === 'TEAM' ? r.team?.name : r.user?.fullName}</strong>
                    <div className="subtle">{r.type === 'TEAM' ? r.teamMembers.join(', ') : `${r.user?.email}${r.user?.faculty ? ` · ${r.user.faculty.name}` : ''}`}</div>
                  </td>
                  <td data-label="Type">{r.type === 'TEAM' ? (r.formedAutomatically ? 'Formed team' : 'Team') : 'Individual'}</td>
                  <td data-label="Registered">{fmtDate(r.registrationDate)}</td>
                  <td data-label="Status"><RegistrationStatusBadge status={r.status} /></td>
                  <td className="actions">
                    {canDecide && r.status === 'PENDING' && <Button size="sm" busy={busy === `approve${r.id}`} onClick={() => act(r, 'approve')}>Approve</Button>}{' '}
                    {canDecide && (r.status === 'PENDING' || r.status === 'APPROVED') && <Button size="sm" variant="danger-ghost" busy={busy === `reject${r.id}`} onClick={() => act(r, 'reject')}>Reject</Button>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : <Empty title="No registrations yet">Players and captains register from the tournament's public page while registration is open.</Empty>}
    </Panel>
  );
}

function FormationTab({ d, onChange }: { d: TournamentDetail; onChange: () => void }) {
  const pool = useApi<FormationResult>(`/api/tournaments/${d.summary.id}/team-formation`);
  const [result, setResult] = useState<FormationResult | null>(null);
  const { run, busy } = useAction();
  const size = d.summary.sport.teamSize;
  const waiting = pool.data?.unplacedPlayers ?? [];
  const form = async () => {
    const r = await run('form', () => api.post<FormationResult>(`/api/tournaments/${d.summary.id}/team-formation`),
      (x) => `${x.formedTeams.length} team(s) formed by random draw. Approve them in Registrations to confirm.`);
    if (r.ok && r.data) { setResult(r.data); pool.reload(); onChange(); }
  };
  return (
    <div className="grid-2" style={{ alignItems: 'start' }}>
      <Panel title="Approved players without a team" flush>
        {pool.loading ? <Loading /> : waiting.length ? (
          <ul className="list">{waiting.map((u) => <li key={u.id}><strong>{u.fullName}</strong><div className="subtle">{u.faculty?.name ?? 'No faculty'}</div></li>)}</ul>
        ) : <Empty title="Nobody is waiting">Approved individual registrations appear here until they are placed in a team.</Empty>}
      </Panel>
      <div className="stack">
        <Panel title="Form teams by random draw">
          <p className="muted" style={{ marginBottom: 'var(--s-3)' }}>
            Players are shuffled and grouped into teams of {size}. There is no skill matching. Players who don't fill a complete team stay on the waiting list.
          </p>
          {d.summary.registrationOpen && <div style={{ marginBottom: 'var(--s-3)' }}><Notice tone="warning">Close registration before forming teams.</Notice></div>}
          <Button icon={<Shuffle />} busy={busy === 'form'} disabled={waiting.length < size || d.summary.registrationOpen || d.hasFixtures} onClick={form}>
            Form {Math.floor(waiting.length / size)} team{Math.floor(waiting.length / size) === 1 ? '' : 's'}
          </Button>
        </Panel>
        {result && (
          <Panel title="Formed teams">
            {result.formedTeams.map((t) => <div key={t.id} style={{ marginBottom: 'var(--s-3)' }}><strong>{t.name}</strong><div className="subtle">{t.members.map((m) => m.fullName).join(', ')}</div></div>)}
            {result.unplacedPlayers.length > 0 && <Notice tone="info">{result.unplacedPlayers.length} player(s) could not be placed: {result.unplacedPlayers.map((u) => u.fullName).join(', ')}.</Notice>}
          </Panel>
        )}
      </div>
    </div>
  );
}

function VenuesTab({ d, onChange }: { d: TournamentDetail; onChange: () => void }) {
  const all = useApi<VenueView[]>('/api/venues');
  const [pick, setPick] = useState('');
  const { run, busy } = useAction();
  const available = (all.data ?? []).filter((v) => !d.venues.some((x) => x.id === v.id));
  return (
    <Panel title="Venues used by this tournament" actions={<Link className="btn btn-ghost btn-sm" to="/venues">Manage all venues</Link>}>
      {d.venues.length ? (
        <ul className="list" style={{ margin: '0 calc(-1 * var(--s-5)) var(--s-4)' }}>
          {d.venues.map((v) => (
            <li key={v.id} className="list-row">
              <div><strong>{v.name}</strong><div className="subtle">{v.venueType} · {v.location}</div></div>
              <div className="row">
                {!v.available && <Badge tone="red">Unavailable</Badge>}
                <Button size="sm" variant="danger-ghost" busy={busy === `rm${v.id}`} onClick={async () => { if ((await run(`rm${v.id}`, () => api.del(`/api/tournaments/${d.summary.id}/venues/${v.id}`), 'Venue removed.')).ok) onChange(); }}>Remove</Button>
              </div>
            </li>
          ))}
        </ul>
      ) : <div style={{ marginBottom: 'var(--s-4)' }}><Notice tone="warning">Assign at least one venue before generating the schedule.</Notice></div>}
      <div className="inline-form">
        <SelectField label="Add a venue" value={pick} onChange={(e) => setPick(e.target.value)}>
          <option value="">Choose a venue</option>
          {available.map((v) => <option key={v.id} value={v.id} disabled={!v.available}>{v.name} – {v.location}{v.available ? '' : ' (unavailable)'}</option>)}
        </SelectField>
        <Button disabled={!pick} busy={busy === 'add'} onClick={async () => { if ((await run('add', () => api.post(`/api/tournaments/${d.summary.id}/venues/${pick}`), 'Venue assigned.')).ok) { setPick(''); onChange(); } }}>Add venue</Button>
      </div>
    </Panel>
  );
}

function FixturesTab({ d, onChange }: { d: TournamentDetail; onChange: () => void }) {
  const rounds = useApi<RoundView[]>(`/api/tournaments/${d.summary.id}/rounds`);
  const [venueId, setVenueId] = useState(String(d.venues.find((v) => v.available)?.id ?? ''));
  const [start, setStart] = useState(todayIso() > d.summary.startDate ? todayIso() : d.summary.startDate);
  const { run, busy } = useAction();
  const feedback = useFeedback();
  const unscheduled = (rounds.data ?? []).flatMap((r) => r.matches).filter((m) => !m.matchDate && m.status === 'SCHEDULED').length;
  const noReferee = (rounds.data ?? []).flatMap((r) => r.matches).filter((m) => !m.referees.length && m.status !== 'FINISHED' && m.status !== 'CANCELLED').length;

  const generate = async () => {
    if (!(await feedback.confirm({ title: 'Generate fixtures?', message: `${d.approvedTeams} approved teams will be drawn into ${d.summary.format === 'KNOCKOUT' ? 'a knockout bracket' : 'round-robin matchdays'}. Registrations can't change afterwards.`, confirmLabel: 'Generate fixtures' }))) return;
    if ((await run('fixtures', () => api.post(`/api/tournaments/${d.summary.id}/fixtures`), 'Fixtures generated. Teams have been notified.')).ok) { rounds.reload(); onChange(); }
  };
  const schedule = async () => {
    if ((await run('schedule', () => api.post(`/api/tournaments/${d.summary.id}/schedule`, { venueId: Number(venueId), startDate: start }), 'Schedule generated without venue conflicts. Teams have been notified.')).ok) { rounds.reload(); onChange(); }
  };

  if (!d.hasFixtures) {
    return (
      <Panel title="Generate fixtures">
        <p className="muted" style={{ marginBottom: 'var(--s-3)' }}>{d.approvedTeams} approved team{d.approvedTeams === 1 ? '' : 's'}. At least two are needed. Close registration and confirm formed teams first.</p>
        <Button icon={<Swords />} busy={busy === 'fixtures'} disabled={d.approvedTeams < 2 || d.summary.registrationOpen || d.summary.status === 'CANCELLED'} onClick={generate}>Generate fixtures</Button>
      </Panel>
    );
  }
  return (
    <div className="stack">
      {unscheduled > 0 && (
        <Panel title="Generate match schedule">
          <div className="inline-form">
            <SelectField label="Venue" value={venueId} onChange={(e) => setVenueId(e.target.value)}>
              <option value="">Choose a venue</option>
              {d.venues.map((v) => <option key={v.id} value={v.id} disabled={!v.available}>{v.name}</option>)}
            </SelectField>
            <TextField label="First match day" type="date" min={todayIso()} value={start} onChange={(e) => setStart(e.target.value)} />
            <Button icon={<CalendarPlus />} disabled={!venueId} busy={busy === 'schedule'} onClick={schedule}>Schedule {unscheduled} match{unscheduled === 1 ? '' : 'es'}</Button>
          </div>
          <p className="subtle" style={{ marginTop: 8 }}>One round per day, two-hour slots from 10:00. Slots already taken at the venue are skipped. Team availability is not considered.</p>
        </Panel>
      )}
      {noReferee > 0 && <Notice tone="warning">{noReferee} match{noReferee === 1 ? ' has' : 'es have'} no referee. Open a match to assign one.</Notice>}
      <Panel flush title="Matches">
        {rounds.loading ? <Loading /> : (rounds.data ?? []).map((r) => (
          <div key={r.id}>
            <div className="panel-head"><h3>{r.name}</h3>{r.finished && <Badge tone="grey">Completed</Badge>}</div>
            {r.matches.map((m: MatchView) => (
              <MatchRow key={m.id} m={m} actions={<Link className="btn btn-secondary btn-sm" to={`/matches/${m.id}`}>{m.referees.length ? 'Manage' : 'Assign referee'}</Link>} />
            ))}
          </div>
        ))}
      </Panel>
    </div>
  );
}

function AnnouncePanel({ tournamentId }: { tournamentId: number }) {
  const [message, setMessage] = useState('');
  const { run, busy } = useAction();
  return (
    <Panel title="Announcement">
      <form className="stack" onSubmit={async (e) => { e.preventDefault(); if ((await run('announce', () => api.post(`/api/tournaments/${tournamentId}/announce`, { message }), 'Announcement sent to every registered player.')).ok) setMessage(''); }}>
        <TextArea label="Message to registered teams and players" value={message} maxLength={500} onChange={(e) => setMessage(e.target.value)} hint="Delivered as an in-app notification." />
        <div className="row"><Button type="submit" icon={<Megaphone />} disabled={!message.trim()} busy={busy === 'announce'}>Send announcement</Button></div>
      </form>
    </Panel>
  );
}

// ------------------------------------------------------------------ venues
export function VenuesPage() {
  const venues = useApi<VenueView[]>('/api/venues');
  const [editing, setEditing] = useState<VenueView | 'new' | null>(null);
  const { run, busy } = useAction();
  const feedback = useFeedback();
  const toggle = async (v: VenueView) => {
    if ((await run(`t${v.id}`, () => api.put(`/api/venues/${v.id}/availability`, { available: !v.available }), v.available ? `${v.name} marked unavailable.` : `${v.name} is available again.`)).ok) venues.reload();
  };
  const remove = async (v: VenueView) => {
    if (!(await feedback.confirm({ title: `Delete ${v.name}?`, message: 'Venues used by tournaments or matches cannot be deleted; mark them unavailable instead.', confirmLabel: 'Delete venue', danger: true }))) return;
    if ((await run(`d${v.id}`, () => api.del(`/api/venues/${v.id}`), 'Venue deleted.')).ok) venues.reload();
  };
  return (
    <>
      <PageHeader title="Venues" description="Sports facilities available for matches. The scheduler never books two overlapping matches at the same venue."
        actions={<Button icon={<Plus />} onClick={() => setEditing('new')}>Add venue</Button>} />
      {venues.error && <ErrorState error={venues.error} onRetry={venues.reload} />}
      <Panel flush>
        {venues.loading ? <Loading /> : venues.data?.length ? (
          <div className="table-wrap">
            <table className="table responsive">
              <thead><tr><th>Venue</th><th>Type</th><th>Location</th><th className="num">Matches</th><th>Availability</th><th /></tr></thead>
              <tbody>
                {venues.data.map((v) => (
                  <tr key={v.id}>
                    <td data-label="Venue"><strong>{v.name}</strong></td>
                    <td data-label="Type">{v.venueType}</td>
                    <td data-label="Location">{v.location}</td>
                    <td data-label="Matches" className="num">{v.scheduledMatches}</td>
                    <td data-label="Availability">{v.available ? <Badge tone="green">Available</Badge> : <Badge tone="red">Unavailable</Badge>}</td>
                    <td className="actions">
                      <Button size="sm" variant="ghost" onClick={() => setEditing(v)}>Edit</Button>
                      <Button size="sm" variant="ghost" busy={busy === `t${v.id}`} onClick={() => toggle(v)}>{v.available ? 'Mark unavailable' : 'Mark available'}</Button>
                      <Button size="sm" variant="danger-ghost" busy={busy === `d${v.id}`} onClick={() => remove(v)}>Delete</Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : <Empty title="No venues yet" action={<Button onClick={() => setEditing('new')}>Add a venue</Button>}>Add the fields, courts and halls where matches are played.</Empty>}
      </Panel>
      {editing && <VenueDialog venue={editing === 'new' ? null : editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); venues.reload(); }} />}
    </>
  );
}

function VenueDialog({ venue, onClose, onSaved }: { venue: VenueView | null; onClose: () => void; onSaved: () => void }) {
  const [v, setV] = useState({ name: venue?.name ?? '', location: venue?.location ?? '', venueType: venue?.venueType ?? '', available: venue?.available ?? true });
  const { run, busy, fieldErrors } = useAction();
  const save = async () => {
    const r = await run('save', () => (venue ? api.put(`/api/venues/${venue.id}`, v) : api.post('/api/venues', v)), venue ? 'Venue updated.' : 'Venue added.');
    if (r.ok) onSaved();
  };
  return (
    <Dialog title={venue ? 'Edit venue' : 'Add venue'} onClose={onClose}
      footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button busy={busy === 'save'} disabled={!v.name.trim() || !v.location.trim() || !v.venueType.trim()} onClick={save}>{venue ? 'Save venue' : 'Add venue'}</Button></>}>
      <form className="stack" onSubmit={(e) => { e.preventDefault(); save(); }}>
        <TextField label="Name" value={v.name} onChange={(e) => setV({ ...v, name: e.target.value })} error={fieldErrors.name} placeholder="Engineering Field A" />
        <TextField label="Type" value={v.venueType} onChange={(e) => setV({ ...v, venueType: e.target.value })} placeholder="Football field, indoor hall, tennis court…" />
        <TextField label="Location" value={v.location} onChange={(e) => setV({ ...v, location: e.target.value })} placeholder="Campus and city" />
        <Checkbox label="Available for new matches" checked={v.available} onChange={(e) => setV({ ...v, available: e.target.checked })} />
      </form>
    </Dialog>
  );
}

// ------------------------------------------------------------------ referee
export function OfficiatePage() {
  const matches = useApi<MatchView[]>('/api/matches/assigned');
  const todo = (matches.data ?? []).filter((m) => m.status !== 'CANCELLED' && !m.result);
  const done = (matches.data ?? []).filter((m) => m.result || m.status === 'CANCELLED');
  return (
    <>
      <PageHeader title="Assigned matches" description="Start and finish your matches, then submit the result. Corrections remain possible while the next round hasn't been played." />
      {matches.error && <ErrorState error={matches.error} onRetry={matches.reload} />}
      <div className="stack">
        <Panel title={`To officiate (${todo.length})`} flush>
          {matches.loading ? <Loading /> : todo.length ? todo.map((m) => <MatchRow key={m.id} m={m} showTournament actions={<Link className="btn btn-primary btn-sm" to={`/matches/${m.id}`}><Whistle aria-hidden />Open</Link>} />)
            : <Empty icon={<Whistle />} title="Nothing to officiate">Organizers assign you to matches; you'll get a notification.</Empty>}
        </Panel>
        {done.length > 0 && (
          <Panel title="Completed" flush>
            {done.map((m) => <MatchRow key={m.id} m={m} showTournament actions={<Link className="btn btn-secondary btn-sm" to={`/matches/${m.id}`}>Details</Link>} />)}
          </Panel>
        )}
      </div>
    </>
  );
}
