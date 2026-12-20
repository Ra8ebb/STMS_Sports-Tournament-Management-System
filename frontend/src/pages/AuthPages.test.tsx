import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../auth/AuthContext';
import { FeedbackProvider } from '../components/Feedback';
import { LoginPage, RegisterPage } from './AuthPages';

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <FeedbackProvider>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/dashboard" element={<p>Dashboard reached</p>} />
          </Routes>
        </AuthProvider>
      </FeedbackProvider>
    </MemoryRouter>,
  );
}

function mockFetch(status: number, body: unknown) {
  return vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } }));
}

afterEach(() => {
  vi.restoreAllMocks();
  localStorage.clear();
});

describe('LoginPage', () => {
  it('shows the server message when credentials are wrong', async () => {
    mockFetch(401, { status: 401, message: 'Invalid email or password.' });
    renderAt('/login');
    await userEvent.type(screen.getByLabelText('Email'), 'shahid@stms.demo');
    await userEvent.type(screen.getByLabelText('Password'), 'wrong-password1');
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password.');
  });

  it('stores the token and navigates to the dashboard on success', async () => {
    const user = { id: 1, fullName: 'Shahid', email: 's@x.io', accountStatus: 'ACTIVE', roles: ['PLAYER'], permissions: [], faculty: null, university: null, administeredUniversity: null, unreadNotifications: 0 };
    const fetchMock = mockFetch(200, { token: 'jwt-token', expiresIn: 3600, user });
    renderAt('/login');
    await userEvent.type(screen.getByLabelText('Email'), 's@x.io');
    await userEvent.type(screen.getByLabelText('Password'), 'Secret123');
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));
    expect(await screen.findByText('Dashboard reached')).toBeInTheDocument();
    expect(localStorage.getItem('stms.token')).toBe('jwt-token');
    expect(fetchMock).toHaveBeenCalledWith('/api/auth/login', expect.objectContaining({ method: 'POST' }));
  });
});

describe('RegisterPage', () => {
  it('validates the form before calling the server', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch');
    renderAt('/register');
    await userEvent.type(screen.getByLabelText('Email'), 'not-an-email');
    await userEvent.type(screen.getByLabelText('Password'), 'short');
    await userEvent.type(screen.getByLabelText('Confirm password'), 'other');
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));
    await waitFor(() => expect(screen.getByText('Enter your full name.')).toBeInTheDocument());
    expect(screen.getByText('Enter a valid email address.')).toBeInTheDocument();
    expect(screen.getByText('Use at least 8 characters with a letter and a digit.')).toBeInTheDocument();
    expect(screen.getByText('The passwords do not match.')).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
