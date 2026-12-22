import { useState, type FormEvent } from 'react';
import { ApiError, type User } from '@ramobo/shared';
import { Link, navigate } from '../router';
import { isNativeShell } from '../native';

interface Props {
  session: User | null;
  onSignIn: (email: string, password: string) => Promise<User>;
  onSignOut: () => Promise<void>;
}

export default function LoginPage({ session, onSignIn, onSignOut }: Props) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const user = await onSignIn(email, password);
      navigate(user.platformRole ? '/platform' : '/app');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Sign in failed. Please try again.');
    } finally {
      setSubmitting(false);
    }
  }

  if (session) {
    return (
      <section className="panel narrow">
        <div className="eyebrow">Signed in</div>
        <h1>Welcome back, {session.displayName}</h1>
        <p className="lead">
          You are signed in as <strong>{session.email}</strong>.
        </p>
        <div className="hero-actions">
          {session.platformRole ? (
            <Link className="button primary" to="/platform">
              Open platform console
            </Link>
          ) : (
            <Link className="button primary" to="/app">
              Open school workspace
            </Link>
          )}
          <button
            className="button ghost"
            type="button"
            onClick={() => {
              void onSignOut();
            }}
          >
            Sign out
          </button>
        </div>
      </section>
    );
  }

  return (
    <section className="panel narrow">
      <div className="eyebrow">Central sign in</div>
      <h1>Sign in to RAMOBO</h1>
      <p className="lead">
        One main domain for platform staff, school administrators, teachers, bursars and parents.
        Your school is selected after sign in from your authorised memberships.
      </p>
      {error && <div className="alert error">{error}</div>}
      <form className="stack-form" onSubmit={handleSubmit}>
        <label className="field">
          <span>Email</span>
          <input
            type="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            autoComplete="email"
            required
            autoFocus
          />
        </label>
        <label className="field">
          <span>Password</span>
          <input
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            autoComplete="current-password"
            required
          />
        </label>
        <button className="button primary" type="submit" disabled={submitting}>
          {submitting ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
      {!isNativeShell() && (
        <p className="fine-print">
          New school? <Link to="/register">Register your school</Link> for a three-month trial.
        </p>
      )}
    </section>
  );
}
