import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, CalendarClock, CheckCheck, ClipboardList } from 'lucide-react';
import { api } from '../api/client';
import type { Inbox, InvitationView, MatchView, RegistrationView } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useAction } from '../hooks/useAction';
import { useApi } from '../hooks/useApi';
import { useFeedback } from '../components/Feedback';
import { MatchRow, RegistrationStatusBadge } from '../components/sport';
import { Badge, Button, Empty, ErrorState, Loading, Notice, PageHeader, Panel, TextField } from '../components/ui';
import { fmtDate, roleLabel } from '../lib/format';

// ------------------------------------------------------------------ dashboard
export function DashboardPage() {
  const { user, can, hasRole } = useAuth();
  const matches = useApi<MatchView[]>('/api/matches/mine');
  const regs = useApi<RegistrationView[]>(can('REGISTER_FOR_TOURNAMENT') ? '/api/registrations/mine' : null);
  const invites = useApi<InvitationView[]>('/api/invitations/mine');
  const assigned = useApi<MatchView[]>(hasRole('REFEREE') ? '/api/matches/assigned' : null);
  if (!user) return null;
  const upcoming = (matches.data ?? []).filter((m) => m.status === 'SCHEDULED' || m.status === 'IN_PROGRESS').slice(0, 5);
  const pendingInvites = (invites.data ?? []).filter((i) => i.status === 'PENDING');
  const toOfficiate = (assigned.data ?? []).filter((m) => m.status !== 'FINISHED' || !m.result).slice(0, 4);
  const activeRegs = (regs.data ?? []).filter((r) => r.status === 'PENDING' || r.status === 'APPROVED');

  return (
    <>
      <PageHeader title={`Hello, ${user.fullName.split(' ')[0]}`}
        description={<>{user.roles.map((r) => roleLabel[r] ?? r).join(', ')}{user.faculty ? ` · ${user.faculty.name}, ${user.university?.name}` : ''}</>}
        actions={<Link className="btn btn-primary" to="/tournaments?status=OPEN">Find a tournament</Link>} />
      {!user.faculty && can('REGISTER_FOR_TOURNAMENT') && (
        <div style={{ marginBottom: 'var(--s-5)' }}>
          <Notice tone="warning">Your account is not yet linked to a faculty. Ask your university administrator to affiliate you – until then you can't register for university tournaments.</Notice>
        </div>
      )}
      <div className="stats" style={{ marginBottom: 'var(--s-6)' }}>
        <div className="stat"><div className="value">{upcoming.length}</div><div className="label">Upcoming matches</div></div>
        <div className="stat"><div className="value">{activeRegs.length}</div><div className="label">Active registrations</div></div>
        <div className="stat"><div className="value">{pendingInvites.length}</div><div className="label">Team invitations</div></div>
        <div className="stat"><div className="value">{user.unreadNotifications}</div><div className="label">Unread notifications</div></div>
      </div>
      <div className="grid-2" style={{ alignItems: 'start' }}>
        <Panel title="Your next matches" actions={<Link className="btn btn-ghost btn-sm" to="/matches">All matches</Link>} flush>
          {matches.loading ? <Loading /> : upcoming.length ? upcoming.map((m) => <MatchRow key={m.id} m={m} showTournament />)
            : <Empty icon={<CalendarClock />} title="No upcoming matches">Matches appear when your team is in a tournament with a schedule.</Empty>}
        </Panel>
        <div className="stack">
          {pendingInvites.length > 0 && (
            <Panel title="Team invitations" actions={<Link className="btn btn-ghost btn-sm" to="/teams">Answer</Link>} flush>
              <ul className="list">{pendingInvites.map((i) => <li key={i.id}><strong>{i.team.name}</strong><div className="subtle">{i.sport} · from {i.captain?.name ?? 'the team'}</div></li>)}</ul>
            </Panel>
          )}
          {toOfficiate.length > 0 && (
            <Panel title="Matches you officiate" actions={<Link className="btn btn-ghost btn-sm" to="/officiate">All</Link>} flush>
              {toOfficiate.map((m) => <MatchRow key={m.id} m={m} showTournament />)}
            </Panel>
          )}
          {can('REGISTER_FOR_TOURNAMENT') && (
            <Panel title="Registrations" actions={<Link className="btn btn-ghost btn-sm" to="/registrations">Manage</Link>} flush>
              {activeRegs.length ? (
                <ul className="list">{activeRegs.slice(0, 5).map((r) => (
                  <li key={r.id} className="list-row">
                    <div><Link to={`/tournaments/${r.tournament.id}`}><strong>{r.tournament.name}</strong></Link><div className="subtle">{r.type === 'TEAM' ? `Team ${r.team?.name}` : 'Individual'}</div></div>
                    <RegistrationStatusBadge status={r.status} />
                  </li>
                ))}</ul>
              ) : <Empty icon={<ClipboardList />} title="You are not registered anywhere yet" />}
            </Panel>
          )}
        </div>
      </div>
    </>
  );
}

// ------------------------------------------------------------------ my matches
export function MyMatchesPage() {
  const matches = useApi<MatchView[]>('/api/matches/mine');
  const [showPast, setShowPast] = useState(false);
  const list = (matches.data ?? []).filter((m) => showPast || m.status === 'SCHEDULED' || m.status === 'IN_PROGRESS');
  return (
    <>
      <PageHeader title="My matches" description="Schedule and results of every team you play for."
        actions={<Button variant="secondary" onClick={() => setShowPast(!showPast)}>{showPast ? 'Hide played matches' : 'Show played matches'}</Button>} />
      {matches.error && <ErrorState error={matches.error} onRetry={matches.reload} />}
      <Panel flush>
        {matches.loading ? <Loading /> : list.length ? list.map((m) => <MatchRow key={m.id} m={m} showTournament />)
          : <Empty icon={<CalendarClock />} title={showPast ? 'No matches yet' : 'No upcoming matches'}>Join a team or register for a tournament to get matches.</Empty>}
      </Panel>
    </>
  );
}

// ------------------------------------------------------------------ registrations
export function RegistrationsPage() {
  const regs = useApi<RegistrationView[]>('/api/registrations/mine');
  const { user } = useAuth();
  const { run, busy } = useAction();
  const feedback = useFeedback();
  const withdraw = async (r: RegistrationView) => {
    if (!(await feedback.confirm({ title: 'Withdraw registration?', message: `Your place in "${r.tournament.name}" becomes available to other players.`, confirmLabel: 'Withdraw', danger: true }))) return;
    if ((await run(`w${r.id}`, () => api.post(`/api/registrations/${r.id}/withdraw`), 'Registration withdrawn.')).ok) regs.reload();
  };
  return (
    <>
      <PageHeader title="My registrations" description="Individual registrations and registrations of the teams you belong to." />
      {regs.error && <ErrorState error={regs.error} onRetry={regs.reload} />}
      <Panel flush>
        {regs.loading ? <Loading /> : regs.data?.length ? (
          <div className="table-wrap">
            <table className="table responsive">
              <thead><tr><th>Tournament</th><th>Type</th><th>Registered</th><th>Status</th><th /></tr></thead>
              <tbody>
                {regs.data.map((r) => {
                  const mine = r.type === 'INDIVIDUAL' ? r.user?.id === user?.id : false;
                  const canWithdraw = (r.status === 'PENDING' || r.status === 'APPROVED') && r.tournamentStatus === 'REGISTRATION_OPEN' && (mine || r.type === 'TEAM');
                  return (
                    <tr key={r.id}>
                      <td data-label="Tournament"><Link to={`/tournaments/${r.tournament.id}`}>{r.tournament.name}</Link></td>
                      <td data-label="Type">{r.type === 'TEAM' ? <>Team {r.team?.name}{r.formedAutomatically && <> <Badge tone="blue">formed by draw</Badge></>}</> : 'Individual'}</td>
                      <td data-label="Registered">{fmtDate(r.registrationDate)}</td>
                      <td data-label="Status"><RegistrationStatusBadge status={r.status} /></td>
                      <td className="actions">{canWithdraw && <Button size="sm" variant="danger-ghost" busy={busy === `w${r.id}`} onClick={() => withdraw(r)}>Withdraw</Button>}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        ) : <Empty icon={<ClipboardList />} title="No registrations yet" action={<Link className="btn btn-primary" to="/tournaments?status=OPEN">Find an open tournament</Link>}>Register alone or with your team from a tournament's page.</Empty>}
      </Panel>
      <p className="subtle" style={{ marginTop: 'var(--s-3)' }}>Team registrations can only be withdrawn by the team captain, while registration is open.</p>
    </>
  );
}

// ------------------------------------------------------------------ notifications
export function NotificationsPage() {
  const inbox = useApi<Inbox>('/api/notifications');
  const { refresh } = useAuth();
  const { run, busy } = useAction();
  const markRead = async () => {
    const r = await run('read', () => api.post<Inbox>('/api/notifications/read'));
    if (r.ok && r.data) { inbox.setData(r.data); refresh(); }
  };
  return (
    <>
      <PageHeader title="Notifications" description="In-app messages about your registrations, teams, matches and results."
        actions={!!inbox.data?.unread && <Button variant="secondary" icon={<CheckCheck />} busy={busy === 'read'} onClick={markRead}>Mark all as read</Button>} />
      {inbox.error && <ErrorState error={inbox.error} onRetry={inbox.reload} />}
      <Panel flush>
        {inbox.loading ? <Loading /> : inbox.data?.notifications.length ? (
          <ul className="list">
            {inbox.data.notifications.map((n, i) => (
              <li key={i} className={`note ${n.unread ? 'unread' : ''}`}>
                <span className="pip" aria-hidden />
                <div><span className="cat">{n.category}</span><div className="msg">{n.message}</div></div>
                <time>{n.receivedAt}</time>
              </li>
            ))}
          </ul>
        ) : <Empty icon={<Bell />} title="No notifications yet">You'll be notified about invitations, registrations, schedules and results.</Empty>}
      </Panel>
    </>
  );
}

// ------------------------------------------------------------------ profile
export function ProfilePage() {
  const { user, refresh } = useAuth();
  const [name, setName] = useState(user?.fullName ?? '');
  const [email, setEmail] = useState(user?.email ?? '');
  const [pw, setPw] = useState({ oldPassword: '', newPassword: '', confirm: '' });
  const { run, busy, fieldErrors } = useAction();
  if (!user) return null;
  const save = async (e: React.FormEvent) => {
    e.preventDefault();
    if ((await run('profile', () => api.put('/api/account/profile', { fullName: name, email }), 'Profile saved.')).ok) refresh();
  };
  const pwMismatch = pw.confirm.length > 0 && pw.confirm !== pw.newPassword;
  const changePw = async (e: React.FormEvent) => {
    e.preventDefault();
    if ((await run('pw', () => api.put('/api/account/password', { oldPassword: pw.oldPassword, newPassword: pw.newPassword }), 'Password changed.')).ok) setPw({ oldPassword: '', newPassword: '', confirm: '' });
  };
  return (
    <>
      <PageHeader title="Profile" description="Your account details. Roles and affiliation are managed by administrators." />
      <div className="grid-2" style={{ alignItems: 'start' }}>
        <Panel title="Account">
          <form onSubmit={save} className="stack">
            <TextField label="Full name" value={name} onChange={(e) => setName(e.target.value)} error={fieldErrors.fullName} />
            <TextField label="Email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} error={fieldErrors.email} />
            <dl className="kv">
              <dt>Roles</dt><dd>{user.roles.map((r) => roleLabel[r] ?? r).join(', ')}</dd>
              <dt>Faculty</dt><dd>{user.faculty ? `${user.faculty.name}, ${user.university?.name}` : 'Not affiliated'}</dd>
              {user.administeredUniversity && <><dt>Administers</dt><dd>{user.administeredUniversity.name}</dd></>}
            </dl>
            <div className="row"><Button type="submit" busy={busy === 'profile'}>Save profile</Button></div>
          </form>
        </Panel>
        <Panel title="Change password">
          <form onSubmit={changePw} className="stack">
            <TextField label="Current password" type="password" autoComplete="current-password" value={pw.oldPassword} onChange={(e) => setPw({ ...pw, oldPassword: e.target.value })} />
            <TextField label="New password" type="password" autoComplete="new-password" hint="At least 8 characters, with a letter and a digit." value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} error={fieldErrors.newPassword} />
            <TextField label="Confirm new password" type="password" autoComplete="new-password" value={pw.confirm} onChange={(e) => setPw({ ...pw, confirm: e.target.value })} error={pwMismatch ? 'The passwords do not match.' : undefined} />
            <div className="row"><Button type="submit" busy={busy === 'pw'} disabled={!pw.oldPassword || !pw.newPassword || pwMismatch}>Change password</Button></div>
          </form>
        </Panel>
      </div>
    </>
  );
}
