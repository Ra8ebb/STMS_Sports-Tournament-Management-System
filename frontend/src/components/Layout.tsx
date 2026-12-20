import { useEffect, useState, type ReactNode } from 'react';
import { Link, NavLink, Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Bell, BarChart3, Building2, CalendarClock, ClipboardList, Dumbbell, FileText, Flag, Home, KeyRound, LayoutDashboard,
  LogOut, MapPinned, Menu, Search, Shield, Trophy, UserCog, UserRound, Users, Whistle,
} from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import { Avatar, Loading } from './ui';

function BrandMark() {
  return (
    <svg className="brand-mark" viewBox="0 0 64 64" aria-hidden>
      <rect width="64" height="64" rx="14" fill="#157263" />
      <path d="M14 18h10v10H14zM14 36h10v10H14zM24 23h8v18h8" fill="none" stroke="#F5F8F6" strokeWidth="4" strokeLinejoin="round" />
      <rect x="40" y="27" width="11" height="10" rx="2" fill="#F2C230" />
    </svg>
  );
}

interface NavItem { to: string; label: string; icon: ReactNode; show: boolean; count?: number; end?: boolean }

export function Layout() {
  const { user, can, hasRole, logout, refresh } = useAuth();
  const [open, setOpen] = useState(false);
  const [q, setQ] = useState('');
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => setOpen(false), [location.pathname]);
  // Keep the unread counter fresh while the app is open.
  useEffect(() => {
    if (!user) return;
    const t = setInterval(() => refresh(), 60_000);
    return () => clearInterval(t);
  }, [user, refresh]);

  const groups: { title: string; items: NavItem[] }[] = [
    {
      title: 'Tournaments',
      items: [
        { to: '/', label: 'Home', icon: <Home />, show: true, end: true },
        { to: '/tournaments', label: 'Browse tournaments', icon: <Trophy />, show: true },
      ],
    },
    {
      title: 'Participate',
      items: [
        { to: '/dashboard', label: 'My dashboard', icon: <LayoutDashboard />, show: !!user },
        { to: '/matches', label: 'My matches', icon: <CalendarClock />, show: !!user, end: true },
        { to: '/teams', label: 'My teams', icon: <Users />, show: can('MANAGE_TEAMS') },
        { to: '/registrations', label: 'My registrations', icon: <ClipboardList />, show: can('REGISTER_FOR_TOURNAMENT') },
      ],
    },
    {
      title: 'Organize',
      items: [
        { to: '/organize', label: 'Run tournaments', icon: <Flag />, show: can('MANAGE_TOURNAMENTS') || can('MANAGE_ALL_TOURNAMENTS') },
        { to: '/venues', label: 'Venues', icon: <MapPinned />, show: can('MANAGE_VENUES') },
      ],
    },
    {
      title: 'Officiate',
      items: [{ to: '/officiate', label: 'Assigned matches', icon: <Whistle />, show: hasRole('REFEREE') }],
    },
    {
      title: 'Administer',
      items: [
        { to: `/universities/${user?.administeredUniversity?.id}`, label: 'My university', icon: <Building2 />, show: can('MANAGE_UNIVERSITY') && !!user?.administeredUniversity },
        { to: '/admin', label: 'Platform overview', icon: <BarChart3 />, show: can('VIEW_STATISTICS'), end: true },
        { to: '/admin/users', label: 'Users', icon: <UserCog />, show: can('MANAGE_USERS') },
        { to: '/admin/roles', label: 'Roles & permissions', icon: <KeyRound />, show: can('MANAGE_ROLES') },
        { to: '/admin/universities', label: 'Universities', icon: <Building2 />, show: can('MANAGE_UNIVERSITIES') },
        { to: '/admin/sports', label: 'Sports', icon: <Dumbbell />, show: can('MANAGE_SPORTS') },
        { to: '/admin/reports', label: 'Reports', icon: <FileText />, show: can('GENERATE_REPORTS') },
      ],
    },
    {
      title: 'Account',
      items: [
        { to: '/notifications', label: 'Notifications', icon: <Bell />, show: !!user, count: user?.unreadNotifications },
        { to: '/profile', label: 'Profile', icon: <UserRound />, show: !!user },
      ],
    },
  ];

  const submitSearch = (e: React.FormEvent) => {
    e.preventDefault();
    navigate(`/tournaments?q=${encodeURIComponent(q.trim())}`);
  };

  return (
    <div className="shell">
      <aside className={`sidebar ${open ? 'open' : ''}`} aria-label="Main navigation">
        <Link to="/" className="brand">
          <BrandMark />
          <div>
            <div className="brand-name">STMS</div>
            <div className="brand-sub">University sports tournaments</div>
          </div>
        </Link>
        <nav className="nav">
          {groups.map((g) => {
            const items = g.items.filter((i) => i.show);
            if (!items.length) return null;
            return (
              <div className="nav-group" key={g.title}>
                <div className="nav-group-title">{g.title}</div>
                {items.map((i) => (
                  <NavLink key={i.to} to={i.to} end={i.end}>
                    {i.icon}
                    <span>{i.label}</span>
                    {!!i.count && <span className="count" aria-label={`${i.count} unread`}>{i.count}</span>}
                  </NavLink>
                ))}
              </div>
            );
          })}
        </nav>
        <div className="sidebar-foot">
          {user ? (
            <button className="btn btn-ghost btn-sm" style={{ color: '#dbe9e3', paddingLeft: 0 }} onClick={() => { logout(); navigate('/'); }}>
              <LogOut aria-hidden /> Log out
            </button>
          ) : 'Knockout and league competitions between universities and their faculties.'}
        </div>
      </aside>
      <div className={`scrim ${open ? 'open' : ''}`} onClick={() => setOpen(false)} aria-hidden />

      <div className="main">
        <header className="topbar">
          <button className="icon-btn menu-toggle" aria-label="Open navigation" aria-expanded={open} onClick={() => setOpen(true)}>
            <Menu />
          </button>
          <form className="topbar-search" role="search" onSubmit={submitSearch}>
            <Search aria-hidden />
            <input aria-label="Search tournaments" placeholder="Search tournaments" value={q} onChange={(e) => setQ(e.target.value)} />
          </form>
          <div className="topbar-actions">
            {user ? (
              <>
                <Link className="icon-btn" to="/notifications" aria-label={`Notifications, ${user.unreadNotifications} unread`}>
                  <Bell />
                  {user.unreadNotifications > 0 && <span className="dot">{user.unreadNotifications > 99 ? '99+' : user.unreadNotifications}</span>}
                </Link>
                <Link className="user-chip" to="/profile" aria-label="Your profile">
                  <Avatar name={user.fullName} />
                  <span>{user.fullName}</span>
                </Link>
              </>
            ) : (
              <>
                <Link className="btn btn-ghost btn-sm" to="/login">Log in</Link>
                <Link className="btn btn-primary btn-sm" to="/register">Create account</Link>
              </>
            )}
          </div>
        </header>
        <main className="content" id="main">
          <Outlet />
        </main>
      </div>
    </div>
  );
}

/** Route guard: requires a logged-in user, and optionally one of the given permissions. */
export function RequireAuth({ children, permission }: { children: ReactNode; permission?: string | string[] }) {
  const { user, ready, can } = useAuth();
  const location = useLocation();
  if (!ready) return <Loading />;
  if (!user) return <Navigate to={`/login?next=${encodeURIComponent(location.pathname + location.search)}`} replace />;
  const needed = permission === undefined ? [] : Array.isArray(permission) ? permission : [permission];
  if (needed.length && !needed.some(can)) {
    return (
      <div className="empty">
        <Shield aria-hidden />
        <h3>You don't have access to this page</h3>
        <p>Your account does not have the permission needed. Ask a system administrator if you need it.</p>
        <Link className="btn btn-secondary" to="/">Back to home</Link>
      </div>
    );
  }
  return <>{children}</>;
}


