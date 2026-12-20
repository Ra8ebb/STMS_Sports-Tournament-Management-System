import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Download, FileText, Plus, Search } from 'lucide-react';
import { api, qs } from '../api/client';
import type { MemberView, Page, ReportView, RoleView, SportView, Statistics, TournamentSummary, UniversityView, UserSummary } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useAction } from '../hooks/useAction';
import { useApi } from '../hooks/useApi';
import { Dialog, useFeedback } from '../components/Feedback';
import { Badge, Button, Checkbox, Empty, ErrorState, Loading, PageHeader, Panel, SelectField, TextArea, TextField } from '../components/ui';
import { fmtDateTime, matchStatusLabel, roleLabel, tournamentStatusLabel } from '../lib/format';
import type { MatchStatus, TournamentStatus } from '../api/types';

// ------------------------------------------------------------------ overview
export function AdminOverviewPage() {
  const stats = useApi<Statistics>('/api/admin/statistics');
  const { can } = useAuth();
  if (stats.loading) return <Loading />;
  if (stats.error) return <ErrorState error={stats.error} onRetry={stats.reload} />;
  const s = stats.data!;
  const totalT = Object.values(s.tournamentsByStatus).reduce((a, b) => a + b, 0);
  const totalM = Object.values(s.matchesByStatus).reduce((a, b) => a + b, 0);
  return (
    <>
      <PageHeader title="Platform overview" description="Live statistics from the database."
        actions={can('GENERATE_REPORTS') && <Link className="btn btn-primary" to="/admin/reports"><FileText aria-hidden />Generate a report</Link>} />
      <div className="stats" style={{ marginBottom: 'var(--s-6)' }}>
        <div className="stat"><div className="value">{s.users}</div><div className="label">User accounts</div></div>
        <div className="stat"><div className="value">{totalT}</div><div className="label">Tournaments</div></div>
        <div className="stat"><div className="value">{s.teams}</div><div className="label">Teams</div></div>
        <div className="stat"><div className="value">{s.registrations}</div><div className="label">Registrations</div></div>
        <div className="stat"><div className="value">{totalM}</div><div className="label">Matches</div></div>
      </div>
      <div className="grid-2">
        <Panel title="Tournaments by status"><Bars data={Object.entries(s.tournamentsByStatus).map(([k, v]) => [tournamentStatusLabel[k as TournamentStatus], v])} /></Panel>
        <Panel title="Matches by status"><Bars data={Object.entries(s.matchesByStatus).map(([k, v]) => [matchStatusLabel[k as MatchStatus], v])} /></Panel>
      </div>
      <div className="stats" style={{ marginTop: 'var(--s-6)' }}>
        <div className="stat"><div className="value">{s.universities}</div><div className="label">Universities</div></div>
        <div className="stat"><div className="value">{s.sports}</div><div className="label">Sports</div></div>
        <div className="stat"><div className="value">{s.venues}</div><div className="label">Venues</div></div>
        <div className="stat"><div className="value">{s.reports}</div><div className="label">Reports generated</div></div>
      </div>
    </>
  );
}

function Bars({ data }: { data: [string, number][] }) {
  const max = Math.max(1, ...data.map(([, v]) => v));
  return (
    <div className="stack" style={{ gap: 0 }}>
      {data.map(([label, value]) => (
        <div key={label} style={{ display: 'grid', gridTemplateColumns: '150px 1fr 36px', gap: 12, alignItems: 'center', marginTop: 8 }}>
          <span className="muted" style={{ fontSize: 'var(--text-sm)' }}>{label}</span>
          <span style={{ height: 12, background: 'var(--surface-sunk)', borderRadius: 999, overflow: 'hidden' }} aria-hidden>
            <span style={{ display: 'block', height: '100%', width: `${(value / max) * 100}%`, background: 'var(--pitch-600)', borderRadius: 999 }} />
          </span>
          <span className="num" style={{ textAlign: 'right', fontWeight: 700 }}>{value}</span>
        </div>
      ))}
    </div>
  );
}

// ------------------------------------------------------------------ users
export function UsersPage() {
  const [q, setQ] = useState('');
  const [search, setSearch] = useState('');
  const users = useApi<UserSummary[]>(`/api/users${qs({ q: search })}`);
  const roles = useApi<RoleView[]>('/api/roles');
  const { user: me } = useAuth();
  const { run, busy } = useAction();
  const feedback = useFeedback();
  const [roleFor, setRoleFor] = useState<UserSummary | null>(null);

  const setStatus = async (u: UserSummary) => {
    const suspend = u.accountStatus === 'ACTIVE';
    if (suspend && !(await feedback.confirm({ title: `Suspend ${u.fullName}?`, message: 'The user is logged out and cannot log in until the account is re-activated.', confirmLabel: 'Suspend account', danger: true }))) return;
    if ((await run(`s${u.id}`, () => api.put(`/api/users/${u.id}/status`, { status: suspend ? 'SUSPENDED' : 'ACTIVE' }), suspend ? 'Account suspended.' : 'Account re-activated.')).ok) users.reload();
  };

  return (
    <>
      <PageHeader title="Users" description="Accounts, their roles and account status." />
      <Panel flush title={
        <form className="inline-form grow" onSubmit={(e) => { e.preventDefault(); setSearch(q.trim()); }}>
          <TextField label="Search by name or email" value={q} onChange={(e) => setQ(e.target.value)} />
          <Button type="submit" variant="secondary" icon={<Search />}>Search</Button>
        </form>}>
        {users.loading ? <Loading /> : users.data?.length ? (
          <div className="table-wrap">
            <table className="table responsive">
              <thead><tr><th>Name</th><th>Roles</th><th>Faculty</th><th>Status</th><th /></tr></thead>
              <tbody>
                {users.data.map((u) => (
                  <tr key={u.id}>
                    <td data-label="Name"><strong>{u.fullName}</strong><div className="subtle">{u.email}</div></td>
                    <td data-label="Roles"><div className="row" style={{ gap: 4, justifyContent: 'inherit' }}>{u.roles.map((r) => <Badge key={r} plain>{roleLabel[r] ?? r}</Badge>)}</div></td>
                    <td data-label="Faculty">{u.faculty ? `${u.faculty.name}` : <span className="subtle">—</span>}</td>
                    <td data-label="Status">{u.accountStatus === 'ACTIVE' ? <Badge tone="green">Active</Badge> : <Badge tone="red">Suspended</Badge>}</td>
                    <td className="actions">
                      <Button size="sm" variant="ghost" onClick={() => setRoleFor(u)}>Roles</Button>
                      {u.id !== me?.id && <Button size="sm" variant={u.accountStatus === 'ACTIVE' ? 'danger-ghost' : 'ghost'} busy={busy === `s${u.id}`} onClick={() => setStatus(u)}>{u.accountStatus === 'ACTIVE' ? 'Suspend' : 'Re-activate'}</Button>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : <Empty title="No user matches this search" />}
      </Panel>
      {roleFor && roles.data && <RolesDialog user={roleFor} roles={roles.data} onClose={() => setRoleFor(null)} onChanged={(u) => { setRoleFor(u); users.reload(); }} />}
    </>
  );
}

function RolesDialog({ user, roles, onClose, onChanged }: { user: UserSummary; roles: RoleView[]; onClose: () => void; onChanged: (u: UserSummary) => void }) {
  const { run, busy } = useAction();
  const toggle = async (role: RoleView, has: boolean) => {
    const r = await run(`r${role.id}`, () => (has ? api.del<UserSummary>(`/api/users/${user.id}/roles/${role.id}`) : api.post<UserSummary>(`/api/users/${user.id}/roles/${role.id}`)),
      has ? `${roleLabel[role.name]} removed.` : `${roleLabel[role.name]} assigned.`);
    if (r.ok && r.data) onChanged(r.data);
  };
  return (
    <Dialog title={`Roles of ${user.fullName}`} onClose={onClose} footer={<Button onClick={onClose}>Done</Button>}>
      <div className="stack">
        {roles.map((role) => {
          const has = user.roles.includes(role.name);
          return (
            <Checkbox key={role.id} checked={has} disabled={busy === `r${role.id}`} onChange={() => toggle(role, has)}
              label={<><strong>{roleLabel[role.name] ?? role.name}</strong><span className="subtle" style={{ display: 'block' }}>{role.description}</span></>} />
          );
        })}
        <p className="subtle">Every account keeps at least one role. Changes take effect immediately.</p>
      </div>
    </Dialog>
  );
}

// ------------------------------------------------------------------ roles & permissions
export function RolesPage() {
  const roles = useApi<RoleView[]>('/api/roles');
  const perms = useApi<{ id: number; name: string; description: string }[]>('/api/permissions');
  const { run, busy } = useAction();
  const { refresh } = useAuth();
  if (roles.loading || perms.loading) return <Loading />;
  if (roles.error) return <ErrorState error={roles.error} />;
  const toggle = async (roleId: number, permId: number, has: boolean) => {
    const r = await run(`${roleId}-${permId}`, () => (has ? api.del(`/api/roles/${roleId}/permissions/${permId}`) : api.post(`/api/roles/${roleId}/permissions/${permId}`)), has ? 'Permission revoked.' : 'Permission granted.');
    if (r.ok) { roles.reload(); refresh(); }
  };
  return (
    <>
      <PageHeader title="Roles & permissions" description="Each role grants a set of permissions. A user's abilities are the union of the permissions of their roles." />
      <Panel flush>
        <div className="table-wrap">
          <table className="table matrix">
            <thead><tr><th>Permission</th>{roles.data!.map((r) => <th key={r.id}>{roleLabel[r.name] ?? r.name}</th>)}</tr></thead>
            <tbody>
              {perms.data!.map((p) => (
                <tr key={p.id}>
                  <td><strong>{p.name.replace(/_/g, ' ').toLowerCase().replace(/^\w/, (c) => c.toUpperCase())}</strong><div className="subtle">{p.description}</div></td>
                  {roles.data!.map((r) => {
                    const has = r.permissions.some((x) => x.id === p.id);
                    return (
                      <td key={r.id}>
                        <input type="checkbox" style={{ width: 18, minHeight: 0, accentColor: 'var(--pitch-700)' }} checked={has} disabled={busy === `${r.id}-${p.id}`}
                          aria-label={`${roleLabel[r.name]}: ${p.name}`} onChange={() => toggle(r.id, p.id, has)} />
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Panel>
    </>
  );
}

// ------------------------------------------------------------------ universities
export function UniversitiesPage() {
  const unis = useApi<UniversityView[]>('/api/universities');
  const [creating, setCreating] = useState(false);
  const navigate = useNavigate();
  return (
    <>
      <PageHeader title="Universities" description="Participating universities and their faculties." actions={<Button icon={<Plus />} onClick={() => setCreating(true)}>Register university</Button>} />
      <Panel flush>
        {unis.loading ? <Loading /> : unis.data?.length ? (
          <ul className="list">
            {unis.data.map((u) => (
              <li key={u.id} className="list-row">
                <div><Link to={`/universities/${u.id}`}><strong>{u.name}</strong></Link><div className="subtle">{u.location} · {u.faculties.length} facult{u.faculties.length === 1 ? 'y' : 'ies'} · {u.faculties.reduce((a, f) => a + f.memberCount, 0)} affiliated participants</div></div>
                <div className="subtle">{u.administrators.length ? `Administered by ${u.administrators.map((a) => a.fullName).join(', ')}` : 'No administrator'}</div>
              </li>
            ))}
          </ul>
        ) : <Empty title="No universities yet" action={<Button onClick={() => setCreating(true)}>Register a university</Button>} />}
      </Panel>
      {creating && <UniversityDialog onClose={() => setCreating(false)} onSaved={(u) => navigate(`/universities/${u.id}`)} />}
    </>
  );
}

function UniversityDialog({ university, onClose, onSaved }: { university?: UniversityView; onClose: () => void; onSaved: (u: UniversityView) => void }) {
  const [f, setF] = useState({ name: university?.name ?? '', location: university?.location ?? '', firstFaculty: '' });
  const { run, busy, fieldErrors } = useAction();
  const save = async () => {
    const r = await run('save', () => (university ? api.put<UniversityView>(`/api/universities/${university.id}`, f) : api.post<UniversityView>('/api/universities', f)), university ? 'University updated.' : 'University registered.');
    if (r.ok && r.data) onSaved(r.data);
  };
  return (
    <Dialog title={university ? 'Edit university' : 'Register university'} onClose={onClose}
      footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button busy={busy === 'save'} disabled={!f.name.trim() || !f.location.trim()} onClick={save}>Save</Button></>}>
      <form className="stack" onSubmit={(e) => { e.preventDefault(); save(); }}>
        <TextField label="Name" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} error={fieldErrors.name} />
        <TextField label="Location" value={f.location} onChange={(e) => setF({ ...f, location: e.target.value })} error={fieldErrors.location} />
        {!university && <TextField label="First faculty" value={f.firstFaculty} onChange={(e) => setF({ ...f, firstFaculty: e.target.value })} hint="A university has at least one faculty. Defaults to “General”." />}
      </form>
    </Dialog>
  );
}

export function UniversityPage() {
  const { id } = useParams();
  const uni = useApi<UniversityView>(`/api/universities/${id}`);
  const members = useApi<MemberView[]>(`/api/universities/${id}/members`);
  const { can } = useAuth();
  const { run, busy } = useAction();
  const feedback = useFeedback();
  const navigate = useNavigate();
  const [facultyName, setFacultyName] = useState('');
  const [aff, setAff] = useState({ email: '', facultyId: '' });
  const [adminEmail, setAdminEmail] = useState('');
  const [editing, setEditing] = useState(false);
  const [renaming, setRenaming] = useState<{ id: number; name: string } | null>(null);
  const [filter, setFilter] = useState('');

  if (uni.loading && !uni.data) return <Loading />;
  if (uni.error) return <ErrorState error={uni.error} onRetry={uni.reload} />;
  const u = uni.data!;
  const reload = () => { uni.reload(); members.reload(); };
  const shown = (members.data ?? []).filter((m) => !filter || String(m.facultyId) === filter);

  return (
    <>
      <PageHeader back={can('MANAGE_UNIVERSITIES') ? { to: '/admin/universities', label: 'Universities' } : undefined} title={u.name} description={u.location}
        actions={<>
          <Button variant="secondary" onClick={() => setEditing(true)}>Edit details</Button>
          {can('MANAGE_UNIVERSITIES') && <Button variant="danger-ghost" busy={busy === 'del'} onClick={async () => {
            if (!(await feedback.confirm({ title: `Remove ${u.name}?`, message: 'Faculties are deleted and participants lose their affiliation. Universities that host tournaments cannot be removed.', confirmLabel: 'Remove university', danger: true }))) return;
            if ((await run('del', () => api.del(`/api/universities/${u.id}`), 'University removed.')).ok) navigate('/admin/universities');
          }}>Remove</Button>}
        </>} />
      <div className="grid-2" style={{ alignItems: 'start' }}>
        <div className="stack">
          <Panel title="Faculties" flush>
            <ul className="list">
              {u.faculties.map((f) => (
                <li key={f.id} className="list-row">
                  <div><strong>{f.name}</strong><div className="subtle">{f.memberCount} affiliated</div></div>
                  <div className="row">
                    <Button size="sm" variant="ghost" onClick={() => setRenaming({ id: f.id, name: f.name })}>Rename</Button>
                    {u.faculties.length > 1 && <Button size="sm" variant="danger-ghost" busy={busy === `f${f.id}`} onClick={async () => {
                      if (!(await feedback.confirm({ title: `Remove ${f.name}?`, message: `${f.memberCount} participant(s) lose their affiliation.`, confirmLabel: 'Remove faculty', danger: true }))) return;
                      if ((await run(`f${f.id}`, () => api.del(`/api/universities/${u.id}/faculties/${f.id}`), 'Faculty removed.')).ok) reload();
                    }}>Remove</Button>}
                  </div>
                </li>
              ))}
              <li>
                <form className="inline-form" onSubmit={async (e) => { e.preventDefault(); if ((await run('fac', () => api.post(`/api/universities/${u.id}/faculties`, { name: facultyName }), 'Faculty added.')).ok) { setFacultyName(''); reload(); } }}>
                  <TextField label="New faculty" value={facultyName} onChange={(e) => setFacultyName(e.target.value)} placeholder="Faculty of Science" />
                  <Button type="submit" variant="secondary" disabled={!facultyName.trim()} busy={busy === 'fac'}>Add faculty</Button>
                </form>
              </li>
            </ul>
          </Panel>
          <Panel title="Administrators" flush>
            <ul className="list">
              {u.administrators.map((a) => (
                <li key={a.id} className="list-row">
                  <div><strong>{a.fullName}</strong><div className="subtle">{a.email}</div></div>
                  <Button size="sm" variant="danger-ghost" busy={busy === `a${a.id}`} onClick={async () => { if ((await run(`a${a.id}`, () => api.del(`/api/universities/${u.id}/administrators/${a.id}`), 'Administrator removed.')).ok) reload(); }}>Remove</Button>
                </li>
              ))}
              <li>
                <form className="inline-form" onSubmit={async (e) => { e.preventDefault(); if ((await run('adm', () => api.post(`/api/universities/${u.id}/administrators`, { email: adminEmail.trim() }), 'Administrator added.')).ok) { setAdminEmail(''); reload(); } }}>
                  <TextField label="Add administrator by email" type="email" value={adminEmail} onChange={(e) => setAdminEmail(e.target.value)} />
                  <Button type="submit" variant="secondary" disabled={!adminEmail.trim()} busy={busy === 'adm'}>Add</Button>
                </form>
              </li>
            </ul>
          </Panel>
        </div>
        <Panel title="Affiliated participants" flush>
          <div className="panel-body">
            <form className="form-grid" onSubmit={async (e) => {
              e.preventDefault();
              if ((await run('aff', () => api.post(`/api/universities/${u.id}/affiliations`, { email: aff.email.trim(), facultyId: Number(aff.facultyId) }), 'Participant affiliated and notified.')).ok) { setAff({ ...aff, email: '' }); reload(); }
            }}>
              <TextField label="Participant's email" type="email" value={aff.email} onChange={(e) => setAff({ ...aff, email: e.target.value })} />
              <SelectField label="Faculty" value={aff.facultyId} onChange={(e) => setAff({ ...aff, facultyId: e.target.value })}>
                <option value="">Choose a faculty</option>
                {u.faculties.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
              </SelectField>
              <div className="span-2 row"><Button type="submit" disabled={!aff.email.trim() || !aff.facultyId} busy={busy === 'aff'}>Affiliate participant</Button><span className="subtle">The user must already have an account.</span></div>
            </form>
          </div>
          <div className="panel-head">
            <h3>{shown.length} participant{shown.length === 1 ? '' : 's'}</h3>
            <SelectField label="Filter by faculty" value={filter} onChange={(e) => setFilter(e.target.value)}>
              <option value="">All faculties</option>
              {u.faculties.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
            </SelectField>
          </div>
          {members.loading ? <Loading /> : shown.length ? (
            <ul className="list">
              {shown.map((m) => (
                <li key={m.userId} className="list-row">
                  <div><strong>{m.fullName}</strong><div className="subtle">{m.email} · {m.facultyName}</div></div>
                  <Button size="sm" variant="danger-ghost" busy={busy === `m${m.userId}`} onClick={async () => { if ((await run(`m${m.userId}`, () => api.del(`/api/universities/${u.id}/affiliations/${m.userId}`), 'Affiliation removed.')).ok) reload(); }}>Remove</Button>
                </li>
              ))}
            </ul>
          ) : <Empty title="No affiliated participants">Affiliate registered users so they can enter this university's tournaments.</Empty>}
        </Panel>
      </div>
      {editing && <UniversityDialog university={u} onClose={() => setEditing(false)} onSaved={() => { setEditing(false); reload(); }} />}
      {renaming && (
        <Dialog title="Rename faculty" onClose={() => setRenaming(null)} footer={<><Button variant="secondary" onClick={() => setRenaming(null)}>Cancel</Button>
          <Button busy={busy === 'ren'} disabled={!renaming.name.trim()} onClick={async () => { if ((await run('ren', () => api.put(`/api/universities/${u.id}/faculties/${renaming.id}`, { name: renaming.name }), 'Faculty renamed.')).ok) { setRenaming(null); reload(); } }}>Save</Button></>}>
          <TextField label="Faculty name" value={renaming.name} onChange={(e) => setRenaming({ ...renaming, name: e.target.value })} />
        </Dialog>
      )}
    </>
  );
}

// ------------------------------------------------------------------ sports
export function SportsPage() {
  const sports = useApi<SportView[]>('/api/sports');
  const [editing, setEditing] = useState<SportView | 'new' | null>(null);
  const { run, busy } = useAction();
  const feedback = useFeedback();
  return (
    <>
      <PageHeader title="Sports" description="Supported sports with their team size and rules. Tournaments use one of two formats: knockout or league."
        actions={<Button icon={<Plus />} onClick={() => setEditing('new')}>Add sport</Button>} />
      <Panel flush>
        {sports.loading ? <Loading /> : (
          <div className="table-wrap">
            <table className="table responsive">
              <thead><tr><th>Sport</th><th className="num">Team size</th><th>Rules</th><th /></tr></thead>
              <tbody>
                {sports.data?.map((s) => (
                  <tr key={s.id}>
                    <td data-label="Sport"><strong>{s.name}</strong></td>
                    <td data-label="Team size" className="num">{s.teamSize}</td>
                    <td data-label="Rules" style={{ maxWidth: 480 }}><span className="muted" style={{ fontSize: 'var(--text-sm)' }}>{s.rules}</span></td>
                    <td className="actions">
                      <Button size="sm" variant="ghost" onClick={() => setEditing(s)}>Edit</Button>
                      <Button size="sm" variant="danger-ghost" busy={busy === `d${s.id}`} onClick={async () => {
                        if (!(await feedback.confirm({ title: `Delete ${s.name}?`, message: 'Sports used by teams or tournaments cannot be deleted.', confirmLabel: 'Delete sport', danger: true }))) return;
                        if ((await run(`d${s.id}`, () => api.del(`/api/sports/${s.id}`), 'Sport deleted.')).ok) sports.reload();
                      }}>Delete</Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>
      {editing && <SportDialog sport={editing === 'new' ? null : editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); sports.reload(); }} />}
    </>
  );
}

function SportDialog({ sport, onClose, onSaved }: { sport: SportView | null; onClose: () => void; onSaved: () => void }) {
  const [f, setF] = useState({ name: sport?.name ?? '', teamSize: String(sport?.teamSize ?? 5), rules: sport?.rules ?? '' });
  const { run, busy, fieldErrors } = useAction();
  const save = async () => {
    const body = { ...f, teamSize: Number(f.teamSize) };
    if ((await run('save', () => (sport ? api.put(`/api/sports/${sport.id}`, body) : api.post('/api/sports', body)), sport ? 'Sport updated.' : 'Sport added.')).ok) onSaved();
  };
  return (
    <Dialog title={sport ? `Edit ${sport.name}` : 'Add sport'} onClose={onClose}
      footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button><Button busy={busy === 'save'} disabled={!f.name.trim() || !f.rules.trim()} onClick={save}>Save sport</Button></>}>
      <form className="stack" onSubmit={(e) => { e.preventDefault(); save(); }}>
        <TextField label="Name" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} error={fieldErrors.name} />
        <TextField label="Players per team" type="number" min={1} max={30} value={f.teamSize} onChange={(e) => setF({ ...f, teamSize: e.target.value })} error={fieldErrors.teamSize} hint="Locked once teams or tournaments use the sport." />
        <TextArea label="Rules" value={f.rules} onChange={(e) => setF({ ...f, rules: e.target.value })} error={fieldErrors.rules} />
      </form>
    </Dialog>
  );
}

// ------------------------------------------------------------------ reports
export function ReportsPage() {
  const reports = useApi<ReportView[]>('/api/reports');
  const tournaments = useApi<Page<TournamentSummary>>('/api/tournaments?status=ALL&size=100');
  const [title, setTitle] = useState('');
  const [selected, setSelected] = useState<number[]>([]);
  const [viewing, setViewing] = useState<ReportView | null>(null);
  const { run, busy } = useAction();
  const feedback = useFeedback();

  const generate = async (e: React.FormEvent) => {
    e.preventDefault();
    const r = await run('gen', () => api.post<ReportView>('/api/reports', { title, tournamentIds: selected }), 'Report generated.');
    if (r.ok && r.data) { setTitle(''); setSelected([]); reports.reload(); setViewing(r.data); }
  };
  const download = async (r: ReportView) => {
    try { await api.download(`/api/reports/${r.id}/pdf`, `stms-report-${r.id}.pdf`); } catch (err) { feedback.error((err as Error).message); }
  };

  return (
    <>
      <PageHeader title="Reports" description="Participation and statistics reports covering one or more tournaments, exported as PDF." />
      <div className="grid-2" style={{ alignItems: 'start' }}>
        <Panel title="Generate a report">
          <form className="stack" onSubmit={generate}>
            <TextField label="Title" value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Spring participation report" maxLength={150} />
            <fieldset>
              <legend style={{ fontSize: 'var(--text-sm)', fontFamily: 'var(--font-body)', fontWeight: 600 }}>Tournaments covered</legend>
              <div className="stack" style={{ maxHeight: 260, overflowY: 'auto', gap: 0 }}>
                {tournaments.data?.items.map((t) => (
                  <Checkbox key={t.id} checked={selected.includes(t.id)} onChange={(e) => setSelected(e.target.checked ? [...selected, t.id] : selected.filter((x) => x !== t.id))}
                    label={<>{t.name} <span className="subtle">({tournamentStatusLabel[t.status]})</span></>} />
                ))}
              </div>
            </fieldset>
            <div className="row"><Button type="submit" icon={<FileText />} disabled={!title.trim() || !selected.length} busy={busy === 'gen'}>Generate report</Button></div>
          </form>
        </Panel>
        <Panel title="Generated reports" flush>
          {reports.loading ? <Loading /> : reports.data?.length ? (
            <ul className="list">
              {reports.data.map((r) => (
                <li key={r.id} className="list-row">
                  <div><button className="btn btn-ghost btn-sm" style={{ padding: 0 }} onClick={() => setViewing(r)}><strong>{r.title}</strong></button>
                    <div className="subtle">{fmtDateTime(r.generatedAt)} · {r.generatedBy.name} · {r.tournaments.length} tournament(s)</div></div>
                  <Button size="sm" variant="secondary" icon={<Download />} onClick={() => download(r)}>PDF</Button>
                </li>
              ))}
            </ul>
          ) : <Empty icon={<FileText />} title="No reports yet">Pick tournaments on the left to generate the first one.</Empty>}
        </Panel>
      </div>
      {viewing && (
        <Dialog wide title={viewing.title} onClose={() => setViewing(null)}
          footer={<><Button variant="secondary" onClick={() => setViewing(null)}>Close</Button><Button icon={<Download />} onClick={() => download(viewing)}>Download PDF</Button></>}>
          <div className="pre">{viewing.content}</div>
        </Dialog>
      )}
    </>
  );
}


