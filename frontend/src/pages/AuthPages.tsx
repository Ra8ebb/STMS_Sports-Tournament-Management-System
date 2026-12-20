import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { Button, Notice, TextField } from '../components/ui';

function AuthFrame({ children }: { children: React.ReactNode }) {
  return (
    <div className="auth">
      <aside className="auth-side">
        <Link to="/" className="brand" style={{ padding: 0 }}>
          <div className="brand-name">STMS</div>
        </Link>
        <div>
          <h2>One place for every faculty tournament.</h2>
          <p style={{ marginTop: 'var(--s-4)', maxWidth: '40ch', color: '#c6dad2' }}>
            Registration, teams, fixtures, venues, referees, results and standings — no more spreadsheets and group chats.
          </p>
        </div>
        <span className="pitch-lines" aria-hidden />
        <p style={{ fontSize: 'var(--text-xs)', color: '#8fb0a4' }}>Football · Basketball · Volleyball · Tennis · Table tennis</p>
      </aside>
      <div className="auth-form">
        <div className="auth-card">{children}</div>
      </div>
    </div>
  );
}

const DEMO = [
  ['Player (team captain)', 'shahid@stms.demo'],
  ['Tournament organizer', 'abdelrahman@stms.demo'],
  ['Referee', 'ali@stms.demo'],
  ['University administrator', 'abdelraouf@stms.demo'],
  ['System administrator', 'sally@stms.demo'],
];

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(email, password);
      const next = params.get('next');
      navigate(next && next.startsWith('/') ? next : '/dashboard', { replace: true });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Login failed.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthFrame>
      <h1>Log in</h1>
      <p className="muted" style={{ marginBottom: 'var(--s-6)' }}>Welcome back. Use the email you registered with.</p>
      <form className="stack" onSubmit={submit} noValidate>
        {error && <Notice tone="error">{error}</Notice>}
        <TextField label="Email" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
        <TextField label="Password" type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
        <Button type="submit" block busy={busy} disabled={!email || !password}>Log in</Button>
      </form>
      <p style={{ marginTop: 'var(--s-5)' }} className="muted">New to STMS? <Link to="/register">Create an account</Link></p>
      {import.meta.env.VITE_SHOW_DEMO_ACCOUNTS !== 'false' && (
        <div className="demo-accounts" style={{ marginTop: 'var(--s-6)' }}>
          <strong>Demo accounts</strong> (password <code>Stms@2026</code>, available when demo data is loaded):
          <ul style={{ margin: '6px 0 0', paddingLeft: 18 }}>
            {DEMO.map(([role, mail]) => (
              <li key={mail}>{role}: <button type="button" onClick={() => { setEmail(mail); setPassword('Stms@2026'); }}>{mail}</button></li>
            ))}
          </ul>
        </div>
      )}
    </AuthFrame>
  );
}

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ fullName: '', email: '', password: '', confirm: '' });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [k]: e.target.value });

  const validate = () => {
    const e: Record<string, string> = {};
    if (!form.fullName.trim()) e.fullName = 'Enter your full name.';
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) e.email = 'Enter a valid email address.';
    if (form.password.length < 8 || !/[A-Za-z]/.test(form.password) || !/\d/.test(form.password)) e.password = 'Use at least 8 characters with a letter and a digit.';
    if (form.confirm !== form.password) e.confirm = 'The passwords do not match.';
    setErrors(e);
    return Object.keys(e).length === 0;
  };

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validate()) return;
    setBusy(true);
    setError(null);
    try {
      await register(form.fullName.trim(), form.email.trim(), form.password);
      navigate('/dashboard', { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setErrors(err.fieldErrors);
        setError(err.message);
      } else setError('Registration failed.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthFrame>
      <h1>Create your account</h1>
      <p className="muted" style={{ marginBottom: 'var(--s-6)' }}>You start as a player. Your university administrator links your account to your faculty so you can enter its tournaments.</p>
      <form className="stack" onSubmit={submit} noValidate>
        {error && <Notice tone="error">{error}</Notice>}
        <TextField label="Full name" autoComplete="name" value={form.fullName} onChange={set('fullName')} error={errors.fullName} />
        <TextField label="Email" type="email" autoComplete="email" value={form.email} onChange={set('email')} error={errors.email} />
        <TextField label="Password" type="password" autoComplete="new-password" value={form.password} onChange={set('password')} error={errors.password} hint="At least 8 characters, with a letter and a digit." />
        <TextField label="Confirm password" type="password" autoComplete="new-password" value={form.confirm} onChange={set('confirm')} error={errors.confirm} />
        <Button type="submit" block busy={busy}>Create account</Button>
      </form>
      <p style={{ marginTop: 'var(--s-5)' }} className="muted">Already registered? <Link to="/login">Log in</Link></p>
    </AuthFrame>
  );
}
