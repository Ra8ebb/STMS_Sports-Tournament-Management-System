import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Crown, Plus, UserPlus, Users } from 'lucide-react';
import { api } from '../api/client';
import type { InvitationView, SportView, TeamView } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useAction } from '../hooks/useAction';
import { useApi } from '../hooks/useApi';
import { Dialog, useFeedback } from '../components/Feedback';
import { Avatar, Badge, Button, Empty, ErrorState, Loading, Notice, PageHeader, Panel, SelectField, Tabs, TextField } from '../components/ui';
import { fmtDateTime } from '../lib/format';

type Tab = 'mine' | 'invitations' | 'open';

export function TeamsPage() {
  const teams = useApi<TeamView[]>('/api/teams/mine');
  const invites = useApi<InvitationView[]>('/api/invitations/mine');
  const sports = useApi<SportView[]>('/api/sports');
  const [sportFilter, setSportFilter] = useState('');
  const open = useApi<TeamView[]>(`/api/teams/open${sportFilter ? `?sportId=${sportFilter}` : ''}`);
  const [tab, setTab] = useState<Tab>('mine');
  const [creating, setCreating] = useState(false);
  const { user } = useAuth();
  const { run, busy } = useAction();
  const navigate = useNavigate();
  const pending = (invites.data ?? []).filter((i) => i.status === 'PENDING');

  const answer = async (inv: InvitationView, accept: boolean) => {
    const r = await run(`i${inv.id}`, () => api.post(`/api/invitations/${inv.id}/${accept ? 'accept' : 'decline'}`),
      accept ? `You joined ${inv.team.name}.` : 'Invitation declined. The team keeps its open place.');
    if (r.ok) { invites.reload(); teams.reload(); }
  };
  const join = async (t: TeamView) => {
    const r = await run(`j${t.id}`, () => api.post(`/api/teams/${t.id}/join`), `You joined ${t.name}.`);
    if (r.ok) { open.reload(); teams.reload(); }
  };

  return (
    <>
      <PageHeader title="Teams" description="Create a team and invite players, answer invitations, or join a team that still has open places."
        actions={<Button icon={<Plus />} onClick={() => setCreating(true)}>Create team</Button>} />
      <Tabs label="Team sections" value={tab} onChange={setTab} tabs={[
        { id: 'mine', label: 'My teams', count: teams.data?.length },
        { id: 'invitations', label: 'Invitations', count: pending.length },
        { id: 'open', label: 'Teams with open places' },
      ]} />

      {tab === 'mine' && (
        <Panel flush>
          {teams.error && <ErrorState error={teams.error} onRetry={teams.reload} />}
          {teams.loading ? <Loading /> : teams.data?.length ? (
            <ul className="list">
              {teams.data.map((t) => (
                <li key={t.id} className="list-row">
                  <div>
                    <Link to={`/teams/${t.id}`}><strong>{t.name}</strong></Link>
                    <div className="subtle">{t.sport.name} · {t.members.length} of {t.teamSize} players · {t.openPlaces} open place{t.openPlaces === 1 ? '' : 's'}</div>
                  </div>
                  <div className="row">
                    {t.captain?.id === user?.id && <Badge tone="gold">Captain</Badge>}
                    {t.formedAutomatically && <Badge tone="blue">Formed by draw</Badge>}
                    {!t.sizeValid && <Badge tone="amber">Size incomplete</Badge>}
                  </div>
                </li>
              ))}
            </ul>
          ) : <Empty icon={<Users />} title="You are not in a team yet" action={<Button onClick={() => setCreating(true)}>Create a team</Button>}>Create one and invite friends, or join a team with an open place.</Empty>}
        </Panel>
      )}

      {tab === 'invitations' && (
        <Panel flush>
          {invites.loading ? <Loading /> : invites.data?.length ? (
            <ul className="list">
              {invites.data.map((i) => (
                <li key={i.id} className="list-row">
                  <div>
                    <strong>{i.team.name}</strong>
                    <div className="subtle">{i.sport} · invited by {i.captain?.name ?? 'the team'} · {fmtDateTime(i.sentAt)}</div>
                  </div>
                  {i.status === 'PENDING' ? (
                    <div className="row">
                      <Button size="sm" variant="secondary" busy={busy === `i${i.id}`} onClick={() => answer(i, false)}>Decline</Button>
                      <Button size="sm" busy={busy === `i${i.id}`} onClick={() => answer(i, true)}>Accept</Button>
                    </div>
                  ) : <Badge tone={i.status === 'ACCEPTED' ? 'green' : 'grey'}>{i.status === 'ACCEPTED' ? 'Accepted' : 'Declined'}</Badge>}
                </li>
              ))}
            </ul>
          ) : <Empty title="No invitations">When a captain invites you, the invitation appears here and in your notifications.</Empty>}
        </Panel>
      )}

      {tab === 'open' && (
        <Panel flush title={
          <SelectField label="Sport" value={sportFilter} onChange={(e) => setSportFilter(e.target.value)} className="grow" >
            <option value="">All sports</option>
            {sports.data?.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </SelectField>}>
          {open.loading ? <Loading /> : open.data?.length ? (
            <ul className="list">
              {open.data.map((t) => {
                const member = t.members.some((m) => m.id === user?.id);
                return (
                  <li key={t.id} className="list-row">
                    <div>
                      <strong>{t.name}</strong>
                      <div className="subtle">{t.sport.name} · {t.members.length} of {t.teamSize} players · captain {t.captain?.name ?? '—'}</div>
                    </div>
                    <div className="row">
                      <Badge tone="green">{t.openPlaces} open</Badge>
                      {member ? <Button size="sm" variant="secondary" onClick={() => navigate(`/teams/${t.id}`)}>View</Button>
                        : <Button size="sm" busy={busy === `j${t.id}`} onClick={() => join(t)}>Join team</Button>}
                    </div>
                  </li>
                );
              })}
            </ul>
          ) : <Empty title="No team has an open place">Create your own team instead.</Empty>}
        </Panel>
      )}

      {creating && <CreateTeamDialog sports={sports.data ?? []} onClose={() => setCreating(false)} onCreated={(t) => navigate(`/teams/${t.id}`)} />}
    </>
  );
}

function CreateTeamDialog({ sports, onClose, onCreated }: { sports: SportView[]; onClose: () => void; onCreated: (t: TeamView) => void }) {
  const [name, setName] = useState('');
  const [sportId, setSportId] = useState('');
  const { run, busy, fieldErrors } = useAction();
  const submit = async () => {
    const r = await run('create', () => api.post<TeamView>('/api/teams', { name, sportId: Number(sportId) }), (t) => `${t.name} created. You are its captain.`);
    if (r.ok && r.data) onCreated(r.data);
  };
  return (
    <Dialog title="Create a team" onClose={onClose}
      footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button disabled={!name.trim() || !sportId} busy={busy === 'create'} onClick={submit}>Create team</Button></>}>
      <form className="stack" onSubmit={(e) => { e.preventDefault(); submit(); }}>
        <TextField label="Team name" value={name} onChange={(e) => setName(e.target.value)} error={fieldErrors.name} maxLength={120} />
        <SelectField label="Sport" value={sportId} onChange={(e) => setSportId(e.target.value)}>
          <option value="">Choose a sport</option>
          {sports.map((s) => <option key={s.id} value={s.id}>{s.name} ({s.teamSize} per team)</option>)}
        </SelectField>
        <p className="subtle">You become the captain. All remaining places start as open places; invite players to fill them.</p>
      </form>
    </Dialog>
  );
}

export function TeamPage() {
  const { id } = useParams();
  const team = useApi<TeamView>(`/api/teams/${id}`);
  const { user } = useAuth();
  const { run, busy, fieldErrors } = useAction();
  const feedback = useFeedback();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [places, setPlaces] = useState<string | null>(null);

  if (team.loading && !team.data) return <Loading />;
  if (team.error) return <ErrorState error={team.error} onRetry={team.reload} />;
  if (!team.data) return null;
  const t = team.data;
  const isCaptain = t.captain?.id === user?.id;
  const isMember = t.members.some((m) => m.id === user?.id);
  const maxOpen = t.teamSize - t.members.length;

  const invite = async (e: React.FormEvent) => {
    e.preventDefault();
    if ((await run('invite', () => api.post(`/api/teams/${t.id}/invitations`, { email: email.trim() }), 'Invitation sent.')).ok) { setEmail(''); team.reload(); }
  };
  const remove = async (memberId: number, name: string, self: boolean) => {
    if (!(await feedback.confirm({ title: self ? 'Leave this team?' : `Remove ${name}?`, message: self ? 'You can rejoin only through an invitation or an open place.' : `${name} will be notified.`, confirmLabel: self ? 'Leave team' : 'Remove player', danger: true }))) return;
    const r = await run(`rm${memberId}`, () => api.del(`/api/teams/${t.id}/members/${memberId}`), self ? 'You left the team.' : 'Player removed.');
    if (r.ok) (self ? navigate('/teams') : team.reload());
  };
  const disband = async () => {
    if (!(await feedback.confirm({ title: 'Disband the team?', message: 'Members are notified and the team is deleted. Teams that have registered for a tournament cannot be disbanded.', confirmLabel: 'Disband team', danger: true }))) return;
    if ((await run('disband', () => api.del(`/api/teams/${t.id}`), 'Team disbanded.')).ok) navigate('/teams');
  };
  const savePlaces = async () => {
    if ((await run('places', () => api.put(`/api/teams/${t.id}/open-places`, { openPlaces: Number(places) }), 'Open places updated.')).ok) { setPlaces(null); team.reload(); }
  };

  return (
    <>
      <PageHeader back={{ to: '/teams', label: 'Teams' }} title={t.name}
        description={<>{t.sport.name} · {t.members.length} of {t.teamSize} players · {t.openPlaces} open place{t.openPlaces === 1 ? '' : 's'}{t.formedAutomatically ? ' · formed by random draw' : ''}</>}
        actions={<>
          {isMember && !isCaptain && <Button variant="danger-ghost" onClick={() => remove(user!.id, user!.fullName, true)}>Leave team</Button>}
          {isCaptain && <Button variant="danger-ghost" busy={busy === 'disband'} onClick={disband}>Disband team</Button>}
        </>} />
      {!t.sizeValid && (
        <div style={{ marginBottom: 'var(--s-5)' }}>
          <Notice tone="warning">Members plus open places must equal {t.teamSize}. {isCaptain ? 'Adjust the open places or invite players before registering.' : ''}</Notice>
        </div>
      )}
      <div className="grid-2" style={{ alignItems: 'start' }}>
        <Panel title="Players" flush>
          <ul className="list">
            {t.members.map((m) => (
              <li key={m.id} className="list-row">
                <div className="row"><Avatar name={m.fullName} /><div><strong>{m.fullName}</strong><div className="subtle">{m.faculty ? m.faculty.name : 'No faculty'}</div></div></div>
                <div className="row">
                  {t.captain?.id === m.id && <Badge tone="gold"><Crown size={12} aria-hidden /> Captain</Badge>}
                  {isCaptain && t.captain?.id !== m.id && <Button size="sm" variant="danger-ghost" busy={busy === `rm${m.id}`} onClick={() => remove(m.id, m.fullName, false)}>Remove</Button>}
                </div>
              </li>
            ))}
            {Array.from({ length: t.openPlaces }).map((_, i) => <li key={`o${i}`} className="muted">Open place</li>)}
          </ul>
        </Panel>
        {isCaptain && (
          <div className="stack">
            <Panel title="Invite a player">
              <form className="inline-form" onSubmit={invite}>
                <TextField label="Player's email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} error={fieldErrors.email} />
                <Button type="submit" icon={<UserPlus />} disabled={!email.trim() || maxOpen <= 0} busy={busy === 'invite'}>Send invitation</Button>
              </form>
              {maxOpen <= 0 && <p className="subtle" style={{ marginTop: 8 }}>The team is full.</p>}
              {t.pendingInvitations.length > 0 && (
                <div style={{ marginTop: 'var(--s-4)' }}>
                  <div className="subtle">Waiting for an answer</div>
                  <div className="member-list" style={{ marginTop: 6 }}>{t.pendingInvitations.map((i) => <span className="member" key={i.id}><Avatar name={i.invitedUser.name} />{i.invitedUser.name}</span>)}</div>
                </div>
              )}
            </Panel>
            <Panel title="Open places">
              <p className="muted" style={{ marginBottom: 'var(--s-3)' }}>Open places let other players join without an invitation, and allow a partial team to register where the tournament permits it.</p>
              <div className="inline-form">
                <SelectField label="Open places" value={places ?? String(t.openPlaces)} onChange={(e) => setPlaces(e.target.value)}>
                  {Array.from({ length: Math.max(maxOpen, 0) + 1 }).map((_, n) => <option key={n} value={n}>{n}</option>)}
                </SelectField>
                <Button variant="secondary" disabled={places === null || Number(places) === t.openPlaces} busy={busy === 'places'} onClick={savePlaces}>Save</Button>
              </div>
            </Panel>
          </div>
        )}
      </div>
    </>
  );
}
