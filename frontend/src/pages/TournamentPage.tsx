import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { CalendarClock, Settings2, Trophy, Users } from 'lucide-react';
import { api } from '../api/client';
import type { ParticipantView, RoundView, StandingView, TeamView, TournamentDetail } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useAction } from '../hooks/useAction';
import { useApi } from '../hooks/useApi';
import { Dialog } from '../components/Feedback';
import { Bracket, DateRange, FormatBadge, MatchRow, StandingsTable, TournamentStatusBadge } from '../components/sport';
import { Badge, Button, Empty, ErrorState, Loading, Notice, Panel, SelectField, Tabs } from '../components/ui';
import { fmtDate } from '../lib/format';

type Tab = 'overview' | 'fixtures' | 'standings' | 'teams';

export function TournamentPage() {
  const { id } = useParams();
  const { user, can } = useAuth();
  const navigate = useNavigate();
  const detail = useApi<TournamentDetail>(`/api/tournaments/${id}`);
  const rounds = useApi<RoundView[]>(`/api/tournaments/${id}/rounds`);
  const standings = useApi<StandingView[]>(`/api/tournaments/${id}/standings`);
  const participants = useApi<ParticipantView[]>(`/api/tournaments/${id}/participants`);
  const [tab, setTab] = useState<Tab>('overview');
  const [teamDialog, setTeamDialog] = useState(false);
  const { run, busy } = useAction();

  if (detail.loading && !detail.data) return <Loading />;
  if (detail.error) return <ErrorState error={detail.error} onRetry={detail.reload} />;
  if (!detail.data) return null;
  const d = detail.data;
  const t = d.summary;
  const isLeague = t.format === 'LEAGUE';

  const reloadAll = () => { detail.reload(); participants.reload(); };

  const registerIndividually = async () => {
    if (!user) return navigate(`/login?next=/tournaments/${id}`);
    const r = await run('individual', () => api.post(`/api/tournaments/${id}/registrations/individual`), 'Registration received. You will be notified when the organizer reviews it.');
    if (r.ok) reloadAll();
  };

  const tabs: { id: Tab; label: string; count?: number }[] = [
    { id: 'overview', label: 'Overview' },
    { id: 'fixtures', label: isLeague ? 'Fixtures & results' : 'Bracket', count: d.roundsCount || undefined },
    ...(isLeague ? [{ id: 'standings' as Tab, label: 'Standings' }] : []),
    { id: 'teams', label: 'Teams', count: participants.data?.length },
  ];

  return (
    <>
      <Link className="crumb" to="/tournaments">All tournaments</Link>
      <header className="t-head">
        <div>
          <div className="row"><TournamentStatusBadge t={t} /><FormatBadge format={t.format} /><Badge plain>{t.sport.name}</Badge></div>
          <h1>{t.name}</h1>
          <p className="muted" style={{ maxWidth: '70ch' }}>{t.description || 'No description.'}</p>
        </div>
        <div className="t-cta">
          {t.champion && (
            <div className="b-champion" style={{ padding: 'var(--s-3)' }}>
              <Trophy aria-hidden style={{ width: 26, height: 26, margin: '0 auto 4px' }} />
              <div className="who" style={{ fontSize: '1.2rem' }}>{t.champion.name}</div>
              <div className="subtle" style={{ color: 'inherit' }}>Champion</div>
            </div>
          )}
          {t.registrationOpen && !d.viewer.registered && (!user || can('REGISTER_FOR_TOURNAMENT')) && (
            <>
              <Button busy={busy === 'individual'} onClick={registerIndividually}>Register individually</Button>
              <Button variant="secondary" onClick={() => (user ? setTeamDialog(true) : navigate(`/login?next=/tournaments/${id}`))}>Register my team</Button>
            </>
          )}
          {d.viewer.registered && <Notice tone="success">You are registered in this tournament.</Notice>}
          {d.viewer.canManage && <Link className="btn btn-secondary" to={`/organize/${t.id}`}><Settings2 aria-hidden />Manage tournament</Link>}
        </div>
        <dl className="t-facts">
          <div><dt>Registration</dt><dd>{fmtDate(t.registrationOpenDate)} – {fmtDate(t.registrationCloseDate)}</dd></div>
          <div><dt>Played</dt><dd>{fmtDate(t.startDate)} – {fmtDate(t.endDate)}</dd></div>
          <div><dt>Host</dt><dd>{t.hostUniversity.name}{t.faculty ? ` · ${t.faculty.name} only` : ''}</dd></div>
          <div><dt>Places</dt><dd>{t.placesUsed} of {t.maxParticipants} taken{t.allowsOpenPlaces ? ' · partial teams welcome' : ''}</dd></div>
        </dl>
      </header>

      <Tabs label="Tournament sections" tabs={tabs} value={tab} onChange={setTab} />

      {tab === 'overview' && (
        <div className="grid-2" style={{ alignItems: 'start' }}>
          <Panel title="Rules">
            <p style={{ whiteSpace: 'pre-wrap' }}>{d.rules}</p>
            <hr style={{ border: 0, borderTop: '1px solid var(--line)', margin: 'var(--s-4) 0' }} />
            <dl className="kv">
              <dt>Sport</dt><dd>{t.sport.name}, {t.sport.teamSize} player{t.sport.teamSize > 1 ? 's' : ''} per team</dd>
              <dt>Format</dt><dd>{isLeague ? 'League – every team plays every other team once' : 'Knockout – the loser of each match is eliminated'}</dd>
              {d.points && <><dt>Points</dt><dd>Win {d.points.win}, draw {d.points.draw}, loss {d.points.loss}</dd></>}
              <dt>Organizer</dt><dd>{t.organizer.name}</dd>
            </dl>
          </Panel>
          <div className="stack">
            <Panel title="Venues">
              {d.venues.length ? (
                <ul className="list" style={{ margin: 'calc(-1 * var(--s-5))' }}>
                  {d.venues.map((v) => <li key={v.id}><strong>{v.name}</strong><div className="subtle">{v.venueType} · {v.location}</div></li>)}
                </ul>
              ) : <p className="muted">Venues will be announced by the organizer.</p>}
            </Panel>
            <Panel title="How registration works">
              <p className="muted">
                Register alone and the organizer will place you in a randomly formed team, or register your team as its captain.
                {t.allowsOpenPlaces ? ' Teams may register with open places and complete their squad later.' : ' Teams must be complete when they register.'}
              </p>
              <div style={{ marginTop: 'var(--s-3)' }}><DateRange from={t.registrationOpenDate} to={t.registrationCloseDate} /></div>
            </Panel>
          </div>
        </div>
      )}

      {tab === 'fixtures' && (
        <Panel flush={isLeague} title={isLeague ? undefined : undefined}>
          {rounds.loading && <Loading />}
          {rounds.data && !rounds.data.length && <Empty icon={<CalendarClock />} title="No fixtures yet">The organizer generates fixtures after registration closes.</Empty>}
          {rounds.data && rounds.data.length > 0 && (isLeague ? (
            rounds.data.map((r) => (
              <div key={r.id}>
                <div className="panel-head"><h3>{r.name}</h3>{r.finished && <Badge tone="grey">Completed</Badge>}</div>
                {r.matches.map((m) => <MatchRow key={m.id} m={m} />)}
              </div>
            ))
          ) : <Bracket rounds={rounds.data} champion={t.champion} />)}
        </Panel>
      )}

      {tab === 'standings' && (
        <Panel flush>
          {standings.data?.length ? <StandingsTable standings={standings.data} points={d.points} /> : <Empty title="No standings yet">The table appears when fixtures are generated.</Empty>}
        </Panel>
      )}

      {tab === 'teams' && (
        <Panel flush>
          {participants.data?.length ? (
            <ul className="list">
              {participants.data.map((p) => (
                <li key={p.team.id} className="list-row">
                  <div>
                    <strong>{p.team.name}</strong>
                    <div className="subtle">{p.members} player{p.members === 1 ? '' : 's'}{p.captain ? ` · captain ${p.captain.name}` : ''}</div>
                  </div>
                  {p.formedAutomatically && <Badge tone="blue">Formed by draw</Badge>}
                </li>
              ))}
            </ul>
          ) : <Empty icon={<Users />} title="No approved teams yet">Teams appear here once the organizer approves their registration.</Empty>}
        </Panel>
      )}

      {teamDialog && <RegisterTeamDialog tournamentId={t.id} sportId={t.sport.id} onClose={() => setTeamDialog(false)} onDone={() => { setTeamDialog(false); reloadAll(); }} />}
    </>
  );
}

function RegisterTeamDialog({ tournamentId, sportId, onClose, onDone }: { tournamentId: number; sportId: number; onClose: () => void; onDone: () => void }) {
  const { user } = useAuth();
  const teams = useApi<TeamView[]>('/api/teams/mine');
  const [teamId, setTeamId] = useState('');
  const { run, busy } = useAction();
  const mine = (teams.data ?? []).filter((t) => t.captain?.id === user?.id && t.sport.id === sportId);

  const submit = async () => {
    const r = await run('team', () => api.post(`/api/tournaments/${tournamentId}/registrations/team`, { teamId: Number(teamId) }), 'Team registered. Its members have been notified.');
    if (r.ok) onDone();
  };

  return (
    <Dialog title="Register your team" onClose={onClose}
      footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button disabled={!teamId} busy={busy === 'team'} onClick={submit}>Register team</Button></>}>
      {teams.loading ? <Loading /> : mine.length ? (
        <div className="stack">
          <SelectField label="Team you captain" value={teamId} onChange={(e) => setTeamId(e.target.value)}>
            <option value="">Choose a team</option>
            {mine.map((t) => <option key={t.id} value={t.id}>{t.name} ({t.members.length}/{t.teamSize} players, {t.openPlaces} open)</option>)}
          </SelectField>
          <p className="subtle">The system checks registration dates, eligibility of every member, the team size rule and capacity.</p>
        </div>
      ) : (
        <Notice>You don't captain a team for this sport yet. <Link to="/teams">Create a team</Link> first, then come back.</Notice>
      )}
    </Dialog>
  );
}
