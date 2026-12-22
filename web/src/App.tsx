import { useCallback, useEffect, useState, type ReactNode } from 'react';
import { ApiError, APP_NAME, APP_TAGLINE, MAIN_DOMAIN, type User } from '@ramobo/shared';
import { api, tokenStore } from './api';
import { Link, navigate, usePathname } from './router';
import { isNativeShell } from './native';
import HomePage from './pages/HomePage';
import RegisterPage from './pages/RegisterPage';
import LoginPage from './pages/LoginPage';
import PlatformPage from './pages/PlatformPage';
import SchoolConsole from './pages/SchoolConsole';
import PublicSchoolPage from './pages/PublicSchoolPage';

function RedirectTo({ to }: { to: string }) {
  useEffect(() => {
    navigate(to);
  }, [to]);
  return (
    <section className="panel narrow">
      <p className="muted">Opening your dashboard…</p>
    </section>
  );
}

export default function App() {
  const pathname = usePathname();
  const native = isNativeShell();
  const [session, setSession] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(false);

  useEffect(() => {
    if (!tokenStore.get()) {
      setAuthReady(true);
      return;
    }
    api
      .me()
      .then((user) => setSession(user))
      .catch((err) => {
        if (err instanceof ApiError && err.status === 401) {
          tokenStore.clear();
        }
        setSession(null);
      })
      .finally(() => setAuthReady(true));
  }, []);

  const signIn = useCallback(async (email: string, password: string) => {
    const response = await api.login(email, password);
    tokenStore.set(response.token);
    setSession(response.user);
    return response.user;
  }, []);

  const signOut = useCallback(async () => {
    try {
      await api.logout();
    } catch {
      // The local token is cleared even if the server session already expired.
    }
    tokenStore.clear();
    setSession(null);
    navigate('/');
  }, []);

  useEffect(() => {
    if (native && pathname === '/' && session) {
      navigate(session.platformRole ? '/platform' : '/app');
    }
  }, [native, pathname, session]);

  let page: ReactNode;
  if (pathname === '/') {
    page = native ? (
      <LoginPage session={session} onSignIn={signIn} onSignOut={signOut} />
    ) : (
      <HomePage session={session} />
    );
  } else if (pathname === '/register') {
    page = <RegisterPage />;
  } else if (pathname === '/login') {
    page = <LoginPage session={session} onSignIn={signIn} onSignOut={signOut} />;
  } else if (pathname === '/platform') {
    page = <PlatformPage session={session} authReady={authReady} onSignOut={signOut} />;
  } else if (pathname === '/app') {
    page = <SchoolConsole session={session} authReady={authReady} onSignOut={signOut} />;
  } else if (pathname.startsWith('/schools/')) {
    const slug = decodeURIComponent(pathname.split('/')[2] ?? '');
    page = <PublicSchoolPage slug={slug} />;
  } else {
    page = (
      <section className="panel narrow">
        <div className="eyebrow">404</div>
        <h1>Page not found</h1>
        <p className="lead">The page you requested does not exist on {MAIN_DOMAIN.replace('https://', '')}.</p>
        <Link className="button primary" to="/">
          Back to homepage
        </Link>
      </section>
    );
  }

  if (pathname === '/platform') {
    return <div className="console-page">{page}</div>;
  }

  if (session && (pathname === '/' || pathname === '/login')) {
    return <RedirectTo to={session.platformRole ? '/platform' : '/app'} />;
  }

  return (
    <div className="page">
      <header className="site-header">
        <Link className="brand" to="/">
          <img className="brand-logo" src="/ramobo-logo.svg" alt="RAMOBO logo" width={40} height={40} />
          <div>
            <strong>{APP_NAME}</strong>
            <span>{APP_TAGLINE}</span>
          </div>
        </Link>
        <nav aria-label="Primary">
          <Link to="/">Home</Link>
          {!native && <a href="/#downloads">Downloads</a>}
          {!native && <Link to="/register">Register school</Link>}
          {session?.platformRole && <Link to="/platform">Platform</Link>}
          {session && session.memberships.length > 0 && <Link to="/app">Workspace</Link>}
          {session ? (
            <button
              className="nav-button"
              type="button"
              onClick={() => {
                void signOut();
              }}
            >
              Sign out
            </button>
          ) : (
            <Link to="/login">Sign in</Link>
          )}
        </nav>
      </header>

      <main>{page}</main>

      <footer className="site-footer">
        <span>
          © {new Date().getFullYear()} {APP_NAME}. Smarter Schools. Better Management.
        </span>
        <span className="footer-links">
          <a href={MAIN_DOMAIN}>{MAIN_DOMAIN.replace('https://', '')}</a>
          <a href="https://github.com/braxton0054/RAMBO">GitHub</a>
          {!native && <Link to="/register">Register school</Link>}
        </span>
      </footer>
    </div>
  );
}
