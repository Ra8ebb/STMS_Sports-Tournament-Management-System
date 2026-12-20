import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { CalendarClock, Flag, Play, Square, Whistle, X } from 'lucide-react';
import { api } from '../api/client';
import type { MatchView, TournamentDetail, UserSummary } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useAction } from '../hooks/useAction';
import { useApi } from '../hooks/useApi';
import { useFeedback } from '../components/Feedback';
import { MatchStatusBadge, Scoreline } from '../components/sport';
import { Button, ErrorState, Loading, Notice, Panel, SelectField, TextField } from '../components/ui';
import { fmtDateTime, fmtDay, fmtTime, todayIso } from '../lib/format';

/** Match details; assigned referees update the status and submit/correct results, organizers manage schedule and referees. */
export function MatchPage() {
  const { id } = useParams();
  const { user, can } = useAuth();
  const match = useApi<MatchView>(`/api/matches/${id}`);
  const m = match.data;
  const tournament = useApi<TournamentDetail>(m ? `/api/tournaments/${m.tournament.id}` : null);

  if (match.loading && !m) return <Loading />;
  if (match.error) return <ErrorState error={match.error} onRetry={match.reload} />;
  if (!m) return null;

  const isReferee = !!user && m.referees.some((r) => r.id === user.id);
  const canManage = !!tournament.data?.viewer.canManage;
  const canStatus = (isReferee && can('UPDATE_MATCH_STATUS')) || canManage;
  const canSubmit = isReferee && can('SUBMIT_RESULTS') && m.status === 'FINISHED' && !m.result;
  const canCorrect = !!m.result && can('CORRECT_RESULTS') && (isReferee || canManage);

  return (
    <>
      <Link className="crumb" to={`/tournaments/${m.tournament.id}`}>{m.tournament.name}</Link>
      <header className="t-head" style={{ gridTemplateColumns: '1fr' }}>
        <div className="row between">
          <div className="row"><MatchStatusBadge status={m.status} /><span className="muted">{m.label}</span></div>
          {isReferee && <span className="badge b-gold"><Whistle size={13} aria-hidden /> You officiate this match</span>}
        </div>
        <div style={{ fontSize: '1.35rem', padding: 'var(--s-4) 0' }}><Scoreline m={m} /></div>
        <dl className="t-facts">
          <div><dt>When</dt><dd>{m.matchDate ? `${fmtDay(m.matchDate)}, ${fmtTime(m.startTime)}–${fmtTime(m.endTime)}` : 'Not scheduled yet'}</dd></div>
          <div><dt>Venue</dt><dd>{m.venue ? `${m.venue.name}, ${m.venue.location}` : 'Not assigned'}</dd></div>
          <div><dt>Referees</dt><dd>{m.referees.length ? m.referees.map((r) => r.name).join(', ') : 'Not assigned'}</dd></div>
          <div><dt>Result</dt><dd>{m.result ? `Submitted by ${m.result.submittedBy.name}, ${fmtDateTime(m.result.submittedAt)}` : 'Not submitted'}</dd></div>
        </dl>
      </header>

      <div className="grid-2" style={{ alignItems: 'start' }}>
        {(canStatus || canSubmit || canCorrect) && (
          <div className="stack">
            {canStatus && <StatusPanel m={m} onChange={match.reload} />}
            {canSubmit && <ResultPanel m={m} mode="submit" onDone={match.reload} />}
            {canCorrect && <ResultPanel m={m} mode="correct" onDone={match.reload} />}
          </div>
        )}
        {canManage && tournament.data && (
          <div className="stack">
            <SchedulePanel m={m} venues={tournament.data.venues.map((v) => ({ id: v.id, name: v.name }))} onDone={match.reload} />
            <RefereePanel m={m} onDone={match.reload} />
          </div>
        )}
        {!canStatus && !canSubmit && !canCorrect && !canManage && (
          <Notice>Results and schedule changes are made by the match referee and the tournament organizer. You will be notified of any change.</Notice>
        )}
      </div>
    </>
  );
}

function StatusPanel({ m, onChange }: { m: MatchView; onChange: () => void }) {
  const { run, busy } = useAction();
  const feedback = useFeedback();
  const set = async (status: MatchView['status'], text: string) => {
    if (status === 'CANCELLED' && !(await feedback.confirm({ title: 'Cancel this match?', message: 'The teams are notified and the match will not be played. This cannot be undone.', confirmLabel: 'Cancel match', danger: true }))) return;
    const r = await run(status, () => api.put(`/api/matches/${m.id}/status`, { status }), text);
    if (r.ok) onChange();
  };
  return (
    <Panel title="Match status">
      <div className="row">
        {m.status === 'SCHEDULED' && <Button icon={<Play />} busy={busy === 'IN_PROGRESS'} onClick={() => set('IN_PROGRESS', 'Match started.')}>Start match</Button>}
        {m.status === 'IN_PROGRESS' && <Button icon={<Square />} busy={busy === 'FINISHED'} onClick={() => set('FINISHED', 'Match finished. You can now submit the result.')}>Finish match</Button>}
        {m.status !== 'FINISHED' && m.status !== 'CANCELLED' && m.format === 'LEAGUE' && (
          <Button variant="danger-ghost" icon={<X />} busy={busy === 'CANCELLED'} onClick={() => set('CANCELLED', 'Match cancelled.')}>Cancel match</Button>
        )}
        {(m.status === 'FINISHED' || m.status === 'CANCELLED') && <p className="muted">This match has ended.</p>}
      </div>
      {m.status === 'SCHEDULED' && (!m.firstTeam || !m.secondTeam) && <p className="subtle" style={{ marginTop: 8 }}>The match can start once both teams are known.</p>}
    </Panel>
  );
}

function ResultPanel({ m, mode, onDone }: { m: MatchView; mode: 'submit' | 'correct'; onDone: () => void }) {
  const [a, setA] = useState(mode === 'correct' ? String(m.result!.firstTeamScore) : '');
  const [b, setB] = useState(mode === 'correct' ? String(m.result!.secondTeamScore) : '');
  const { run, busy } = useAction();
  const feedback = useFeedback();
  const valid = /^\d{1,3}$/.test(a) && /^\d{1,3}$/.test(b);
  const draw = valid && a === b && m.format === 'KNOCKOUT';

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (mode === 'correct' && !(await feedback.confirm({ title: 'Correct the result?', message: `The score becomes ${a}–${b}. Standings or the bracket are updated and both teams are notified.`, confirmLabel: 'Correct result' }))) return;
    const body = { firstTeamScore: Number(a), secondTeamScore: Number(b) };
    const r = await run('result', () => (mode === 'submit' ? api.post(`/api/matches/${m.id}/result`, body) : api.put(`/api/matches/${m.id}/result`, body)),
      mode === 'submit' ? 'Result recorded. Both teams have been notified.' : 'Result corrected.');
    if (r.ok) onDone();
  };

  return (
    <Panel title={mode === 'submit' ? 'Submit the result' : 'Correct the result'}>
      <form onSubmit={submit} className="stack">
        <div className="form-grid">
          <TextField label={m.firstTeam?.name ?? 'First team'} inputMode="numeric" value={a} onChange={(e) => setA(e.target.value.replace(/\D/g, '').slice(0, 3))} />
          <TextField label={m.secondTeam?.name ?? 'Second team'} inputMode="numeric" value={b} onChange={(e) => setB(e.target.value.replace(/\D/g, '').slice(0, 3))} />
        </div>
        {draw && <Notice tone="warning">A knockout match needs a winner. Record the penalty shoot-out winner with one extra goal.</Notice>}
        <div className="row"><Button type="submit" icon={<Flag />} disabled={!valid || draw} busy={busy === 'result'}>{mode === 'submit' ? 'Submit result' : 'Save correction'}</Button></div>
      </form>
    </Panel>
  );
}

function SchedulePanel({ m, venues, onDone }: { m: MatchView; venues: { id: number; name: string }[]; onDone: () => void }) {
  const [venueId, setVenueId] = useState(String(m.venue?.id ?? venues[0]?.id ?? ''));
  const [date, setDate] = useState(m.matchDate ?? todayIso(1));
  const [start, setStart] = useState(m.startTime?.slice(0, 5) ?? '10:00');
  const [end, setEnd] = useState(m.endTime?.slice(0, 5) ?? '11:30');
  const { run, busy } = useAction();
  if (m.status !== 'SCHEDULED') return null;
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    const r = await run('schedule', () => api.put(`/api/matches/${m.id}/schedule`, { venueId: Number(venueId), date, startTime: start, endTime: end }),
      m.matchDate ? 'Match rescheduled. Both teams have been notified.' : 'Match scheduled.');
    if (r.ok) onDone();
  };
  return (
    <Panel title={m.matchDate ? 'Reschedule' : 'Schedule'}>
      {venues.length === 0 ? <Notice>Assign a venue to the tournament first.</Notice> : (
        <form onSubmit={submit} className="form-grid">
          <SelectField label="Venue" className="span-2" value={venueId} onChange={(e) => setVenueId(e.target.value)}>
            {venues.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
          </SelectField>
          <TextField label="Date" type="date" min={todayIso()} value={date} onChange={(e) => setDate(e.target.value)} className="span-2" />
          <TextField label="Starts" type="time" value={start} onChange={(e) => setStart(e.target.value)} />
          <TextField label="Ends" type="time" value={end} onChange={(e) => setEnd(e.target.value)} />
          <div className="span-2 row"><Button type="submit" icon={<CalendarClock />} busy={busy === 'schedule'}>Save schedule</Button><span className="subtle">The venue is checked for overlapping matches.</span></div>
        </form>
      )}
    </Panel>
  );
}

function RefereePanel({ m, onDone }: { m: MatchView; onDone: () => void }) {
  const refs = useApi<UserSummary[]>('/api/users/referees');
  const [pick, setPick] = useState('');
  const { run, busy } = useAction();
  const available = (refs.data ?? []).filter((r) => !m.referees.some((x) => x.id === r.id));
  const ended = m.status === 'FINISHED' || m.status === 'CANCELLED';
  return (
    <Panel title="Referees">
      <ul className="list" style={{ margin: '0 calc(-1 * var(--s-5)) var(--s-3)' }}>
        {m.referees.map((r) => (
          <li key={r.id} className="list-row">
            <span>{r.name}</span>
            {!ended && !m.result && <Button size="sm" variant="danger-ghost" busy={busy === `rm${r.id}`} onClick={async () => { if ((await run(`rm${r.id}`, () => api.del(`/api/matches/${m.id}/referees/${r.id}`), 'Referee removed.')).ok) onDone(); }}>Remove</Button>}
          </li>
        ))}
        {!m.referees.length && <li className="muted">No referee assigned yet.</li>}
      </ul>
      {!ended && (
        <div className="inline-form">
          <SelectField label="Assign a referee" value={pick} onChange={(e) => setPick(e.target.value)}>
            <option value="">Choose a referee</option>
            {available.map((r) => <option key={r.id} value={r.id}>{r.fullName}</option>)}
          </SelectField>
          <Button disabled={!pick} busy={busy === 'add'} onClick={async () => { if ((await run('add', () => api.post(`/api/matches/${m.id}/referees`, { userId: Number(pick) }), 'Referee assigned and notified.')).ok) { setPick(''); onDone(); } }}>Assign</Button>
        </div>
      )}
    </Panel>
  );
}
