import { useState } from 'react';
import { api } from './api.js';

export default function Login({ onLogin }) {
  const [form, setForm] = useState({ name: '', password: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const field = key => ({ value: form[key], required: true,
    onChange: e => setForm({ ...form, [key]: e.target.value }) });

  async function submit(e) {
    e.preventDefault();
    setBusy(true); setError('');
    try {
      await api(form, '/bookings?size=1');
      onLogin(form);
    } catch (err) { setError(err.message); setBusy(false); }
  }
  return (
    <main className="login">
      <h1>Travel Reservation</h1>
      <form onSubmit={submit}>
        <label>User name<input {...field('name')} autoComplete="username" /></label>
        <label>Password<input {...field('password')} type="password" autoComplete="current-password" /></label>
        <button className="primary" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
        <p role="alert">{error}</p>
      </form>
    </main>
  );
}
