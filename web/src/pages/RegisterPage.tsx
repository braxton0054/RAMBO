import { useEffect, useState, type FormEvent } from 'react';
import { ApiError, slugifySchoolName, type Plan, type RegistrationResult } from '@ramobo/shared';
import { api } from '../api';
import { Link } from '../router';

export default function RegisterPage() {
  const params = new URLSearchParams(window.location.search);
  const [plans, setPlans] = useState<Plan[]>([]);
  const [schoolName, setSchoolName] = useState('');
  const [slug, setSlug] = useState('');
  const [slugTouched, setSlugTouched] = useState(false);
  const [contactPerson, setContactPerson] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [county, setCounty] = useState('');
  const [registrationNumber, setRegistrationNumber] = useState('');
  const [password, setPassword] = useState('');
  const [planCode, setPlanCode] = useState(params.get('plan') ?? '');
  const [plansLoaded, setPlansLoaded] = useState(false);
  const [publicAbout, setPublicAbout] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [result, setResult] = useState<RegistrationResult | null>(null);

  useEffect(() => {
    api
      .getPlans()
      .then((loaded) => {
        setPlans(loaded);
        if (loaded.length > 0 && !loaded.some((plan) => plan.code === planCode)) {
          setPlanCode(loaded[0].code);
        }
      })
      .catch(() => undefined)
      .finally(() => setPlansLoaded(true));
  }, []);

  function handleSchoolName(value: string) {
    setSchoolName(value);
    if (!slugTouched) {
      setSlug(slugifySchoolName(value));
    }
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    setFieldErrors({});
    try {
      const registration = await api.registerSchool({
        schoolName,
        slug,
        contactPerson,
        email,
        phone,
        county,
        registrationNumber,
        password,
        planCode,
        publicAbout,
      });
      setResult(registration);
      window.scrollTo({ top: 0 });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        setFieldErrors(err.fields ?? {});
      } else {
        setError('Could not submit the registration. Please try again.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  if (result) {
    return (
      <section className="panel narrow">
        <div className="eyebrow">Registration received</div>
        <h1>Thank you, {result.name}</h1>
        <p className="lead">{result.message}</p>
        <div className="notice">
          <strong>Next steps</strong>
          <ol>
            <li>Our platform team reviews your school details.</li>
            <li>Once approved, your three-month trial starts automatically.</li>
            <li>Sign in with <strong>{email}</strong> to open your school workspace.</li>
          </ol>
        </div>
        <div className="hero-actions">
          <Link className="button primary" to="/login">
            Go to sign in
          </Link>
          <Link className="button ghost" to="/">
            Back to homepage
          </Link>
        </div>
      </section>
    );
  }

  return (
    <section className="panel">
      <div className="eyebrow">School registration</div>
      <h1>Register your school</h1>
      <p className="lead">
        Tell us about your school and choose a plan. A platform administrator approves every
        registration before the three-month trial begins on <strong>mtandaolabs.com</strong>.
      </p>
      {error && <div className="alert error">{error}</div>}
      {plansLoaded && plans.length === 0 && (
        <div className="alert error">
          School registration is not open yet: the platform administrator has not published
          subscription plans. Please check back later.
        </div>
      )}
      <form className="form-grid" onSubmit={handleSubmit} noValidate>
        <label className="field span-2">
          <span>School name</span>
          <input
            value={schoolName}
            onChange={(event) => handleSchoolName(event.target.value)}
            placeholder="e.g. Westroad Junior School"
            required
            maxLength={120}
          />
          {fieldErrors.schoolName && <em>{fieldErrors.schoolName}</em>}
        </label>
        <label className="field">
          <span>School link on the main domain</span>
          <input
            value={slug}
            onChange={(event) => {
              setSlugTouched(true);
              setSlug(event.target.value.toLowerCase().replace(/[^a-z0-9-]/g, '-'));
            }}
            placeholder="westroad-junior-school"
            required
            maxLength={60}
          />
          <small>
            Public page: /schools/<strong>{slug || 'your-school'}</strong> — not a subdomain.
          </small>
          {fieldErrors.slug && <em>{fieldErrors.slug}</em>}
        </label>
        <label className="field">
          <span>Contact person</span>
          <input
            value={contactPerson}
            onChange={(event) => setContactPerson(event.target.value)}
            placeholder="Full name of school administrator"
            required
            maxLength={160}
          />
          {fieldErrors.contactPerson && <em>{fieldErrors.contactPerson}</em>}
        </label>
        <label className="field">
          <span>Work email</span>
          <input
            type="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            placeholder="admin@school.ac.ke"
            required
            maxLength={160}
          />
          {fieldErrors.email && <em>{fieldErrors.email}</em>}
        </label>
        <label className="field">
          <span>Phone number</span>
          <input
            value={phone}
            onChange={(event) => setPhone(event.target.value)}
            placeholder="+254 7xx xxx xxx"
            required
            maxLength={30}
          />
          {fieldErrors.phone && <em>{fieldErrors.phone}</em>}
        </label>
        <label className="field">
          <span>County</span>
          <input
            value={county}
            onChange={(event) => setCounty(event.target.value)}
            placeholder="e.g. Nairobi"
            required
            maxLength={80}
          />
          {fieldErrors.county && <em>{fieldErrors.county}</em>}
        </label>
        <label className="field">
          <span>Registration number (optional)</span>
          <input
            value={registrationNumber}
            onChange={(event) => setRegistrationNumber(event.target.value)}
            placeholder="School registration / KEMIS code"
            maxLength={80}
          />
        </label>
        <label className="field">
          <span>Subscription plan</span>
          <select value={planCode} onChange={(event) => setPlanCode(event.target.value)} required>
            {plans.length === 0 && <option value="">No plans available yet</option>}
            {plans.map((plan) => (
              <option key={plan.code} value={plan.code}>
                {plan.name}
              </option>
            ))}
          </select>
          {fieldErrors.planCode && <em>{fieldErrors.planCode}</em>}
        </label>
        <label className="field">
          <span>Admin password</span>
          <input
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            placeholder="At least 8 characters"
            required
            minLength={8}
            maxLength={100}
            autoComplete="new-password"
          />
          {fieldErrors.password && <em>{fieldErrors.password}</em>}
        </label>
        <label className="field span-2">
          <span>Public school description (optional)</span>
          <textarea
            value={publicAbout}
            onChange={(event) => setPublicAbout(event.target.value)}
            rows={3}
            maxLength={400}
            placeholder="A short introduction shown on your public school page."
          />
        </label>
        <div className="form-actions span-2">
          <button className="button primary" type="submit" disabled={submitting || plans.length === 0}>
            {submitting ? 'Submitting…' : 'Submit school registration'}
          </button>
          <Link className="button ghost" to="/login">
            Already registered? Sign in
          </Link>
        </div>
      </form>
    </section>
  );
}
