import { useEffect, useState } from 'react';
import { ApiError, type PublicSchool } from '@ramobo/shared';
import { api } from '../api';
import { Link } from '../router';

export default function PublicSchoolPage({ slug }: { slug: string }) {
  const [school, setSchool] = useState<PublicSchool | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);
    api
      .getPublicSchool(slug)
      .then((result) => {
        if (active) setSchool(result);
      })
      .catch((err) => {
        if (!active) return;
        setSchool(null);
        setError(err instanceof ApiError ? err.message : 'Could not load this school page.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [slug]);

  const accent =
    school?.brandingColor && /^#[0-9a-fA-F]{6}$/.test(school.brandingColor) ? school.brandingColor : '#087E83';
  const initials = school
    ? school.name
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map((word) => word[0]?.toUpperCase())
        .join('')
    : '';

  if (loading) {
    return (
      <section className="panel">
        <p className="muted">Loading school page…</p>
      </section>
    );
  }

  if (error || !school) {
    return (
      <section className="panel narrow">
        <div className="eyebrow">Public school page</div>
        <h1>School page not available</h1>
        <p className="lead">{error ?? 'This school page is not published yet.'}</p>
        <p className="muted">
          School pages appear on the main domain after the school registration is approved.
        </p>
        <div className="hero-actions">
          <Link className="button primary" to="/register">
            Register your school
          </Link>
          <Link className="button ghost" to="/">
            Back to homepage
          </Link>
        </div>
      </section>
    );
  }

  return (
    <article className="public-school" style={{ borderTopColor: accent }}>
      <div className="school-identity">
        {school.logoUrl ? (
          <img className="school-logo" src={school.logoUrl} alt={`${school.name} logo`} />
        ) : (
          <span className="school-initials" style={{ background: accent }}>
            {initials}
          </span>
        )}
        <div>
          <div className="eyebrow">School page · mtandaolabs.com</div>
          <h1>{school.name}</h1>
          <p className="lead">
            {school.county ? `${school.county} County, Kenya · ` : ''}
            Powered by RAMOBO
          </p>
        </div>
      </div>
      {school.publicAbout ? (
        <p className="school-about">{school.publicAbout}</p>
      ) : (
        <p className="school-about muted">This school has not added a public introduction yet.</p>
      )}
      <div className="school-meta">
        <span className={`badge status-${school.status.toLowerCase()}`}>{school.status}</span>
        <span className="meta-chip">Public page: /schools/{school.slug}</span>
      </div>
      <div className="hero-actions">
        <Link className="button primary" to="/login">
          Sign in to RAMOBO
        </Link>
        <Link className="button ghost" to="/">
          About RAMOBO
        </Link>
      </div>
    </article>
  );
}
