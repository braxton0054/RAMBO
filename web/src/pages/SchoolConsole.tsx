import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  ApiError,
  type Learner,
  type SchoolDashboard,
  type SchoolMe,
  type User,
} from '@ramobo/shared';
import { api, SCHOOL_KEY } from '../api';
import { Link, navigate } from '../router';
import AcademicsPanel from './AcademicsPanel';
import GuardiansPanel from './GuardiansPanel';
import AssessmentsPanel from './AssessmentsPanel';
import StaffPanel from './StaffPanel';
import FeesPanel from './FeesPanel';
import AttendancePanel from './AttendancePanel';
import ReportsPanel from './ReportsPanel';

interface Props {
  session: User | null;
  authReady: boolean;
  onSignOut: () => Promise<void>;
}

function formatDate(value: string | null) {
  if (!value) return '—';
  return new Date(value).toLocaleDateString('en-KE', { day: 'numeric', month: 'short', year: 'numeric' });
}

function initialSchoolId(session: User | null): string {
  if (!session || session.memberships.length === 0) return '';
  const saved = window.localStorage.getItem(SCHOOL_KEY);
  if (saved && session.memberships.some((membership) => membership.schoolId === saved)) {
    return saved;
  }
  const preferred =
    session.memberships.find((membership) => membership.schoolStatus === 'ACTIVE' || membership.schoolStatus === 'TRIAL') ??
    session.memberships[0];
  return preferred.schoolId;
}

export default function SchoolConsole({ session, authReady, onSignOut }: Props) {
  const [schoolId, setSchoolId] = useState(() => initialSchoolId(session));
  const [school, setSchool] = useState<SchoolMe | null>(null);
  const [dashboard, setDashboard] = useState<SchoolDashboard | null>(null);
  const [learners, setLearners] = useState<Learner[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<{ code: string; message: string } | null>(null);
  const [admissionNumber, setAdmissionNumber] = useState('');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [formSuccess, setFormSuccess] = useState<string | null>(null);
  const [tab, setTab] = useState<'learners' | 'attendance' | 'academics' | 'assessments' | 'reports' | 'guardians' | 'staff' | 'fees'>('learners');

  const load = useCallback(async () => {
    if (!session) return;
    if (!schoolId) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [schoolData, dashboardData, learnerData] = await Promise.all([
        api.getSchoolMe(schoolId),
        api.getSchoolDashboard(schoolId),
        api.getLearners(schoolId),
      ]);
      setSchool(schoolData);
      setDashboard(dashboardData);
      setLearners(learnerData);
    } catch (err) {
      setSchool(null);
      setDashboard(null);
      setLearners([]);
      if (err instanceof ApiError) {
        setError({ code: err.code, message: err.message });
      } else {
        setError({ code: 'UNKNOWN', message: 'Could not load the school workspace.' });
      }
    } finally {
      setLoading(false);
    }
  }, [schoolId, session]);

  useEffect(() => {
    if (!authReady) return;
    if (!session) {
      navigate('/login');
      return;
    }
    if (session.memberships.length > 0) {
      if (!schoolId || !session.memberships.some((membership) => membership.schoolId === schoolId)) {
        setSchoolId(initialSchoolId(session));
      }
    } else {
      setLoading(false);
    }
  }, [authReady, session, schoolId]);

  useEffect(() => {
    if (authReady && session && schoolId) {
      void load();
    }
  }, [authReady, session, schoolId, load]);

  function changeSchool(nextSchoolId: string) {
    setSchoolId(nextSchoolId);
    window.localStorage.setItem(SCHOOL_KEY, nextSchoolId);
    setFormError(null);
    setFormSuccess(null);
  }

  async function handleAddLearner(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setFormError(null);
    setFormSuccess(null);
    try {
      const created = await api.createLearner({ admissionNumber, firstName, lastName }, schoolId);
      setFormSuccess(`${created.firstName} ${created.lastName} (${created.admissionNumber}) added.`);
      setAdmissionNumber('');
      setFirstName('');
      setLastName('');
      await load();
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Could not add the learner.');
    } finally {
      setSaving(false);
    }
  }

  if (!authReady) {
    return <section className="panel">Loading workspace…</section>;
  }

  if (!session) {
    return (
      <section className="panel narrow">
        <h1>School workspace</h1>
        <p className="lead">Sign in to open your school workspace.</p>
        <Link className="button primary" to="/login">
          Sign in
        </Link>
      </section>
    );
  }

  if (session.memberships.length === 0) {
    return (
      <section className="panel narrow">
        <div className="eyebrow">School workspace</div>
        <h1>No school linked yet</h1>
        <p className="lead">
          Your account <strong>{session.email}</strong> is not linked to a school membership.
          Register a school or contact your school administrator.
        </p>
        <div className="hero-actions">
          <Link className="button primary" to="/register">
            Register a school
          </Link>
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

  if (error && ['SCHOOL_PENDING', 'SCHOOL_SUSPENDED', 'SCHOOL_UNAVAILABLE', 'SCHOOL_ACCESS_DENIED', 'NO_SCHOOL_ACCESS'].includes(error.code)) {
    const title =
      error.code === 'SCHOOL_PENDING'
        ? 'Awaiting approval'
        : error.code === 'SCHOOL_SUSPENDED'
          ? 'School suspended'
          : 'School workspace unavailable';
    return (
      <section className="panel narrow">
        <div className="eyebrow">School workspace</div>
        <h1>{title}</h1>
        <p className="lead">{error.message}</p>
        {error.code === 'SCHOOL_PENDING' && (
          <p className="muted">
            Your registration has been received. Once a platform administrator approves it, the
            three-month trial starts and this workspace opens automatically.
          </p>
        )}
        <div className="hero-actions">
          <button className="button primary" type="button" onClick={() => void load()}>
            Check again
          </button>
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

  const canAddLearners = dashboard ? ['SCHOOL_ADMIN', 'TEACHER'].includes(dashboard.roleCode) : false;

  return (
    <section className="workspace">
      <div className="workspace-head">
        <div>
          <div className="eyebrow">School workspace</div>
          <h1>{school?.name ?? dashboard?.schoolName ?? 'Loading…'}</h1>
          <p className="lead">
            {school?.county ? `${school.county} · ` : ''}
            Main domain workspace for your school.
          </p>
        </div>
        <div className="workspace-user">
          <span>
            {session.displayName} · {session.memberships.find((m) => m.schoolId === schoolId)?.roleCode ?? ''}
          </span>
          <div className="inline-actions">
            {session.memberships.length > 1 && (
              <select
                className="school-switcher"
                value={schoolId}
                onChange={(event) => changeSchool(event.target.value)}
                aria-label="Select school"
              >
                {session.memberships.map((membership) => (
                  <option key={membership.schoolId} value={membership.schoolId}>
                    {membership.schoolName}
                  </option>
                ))}
              </select>
            )}
            <button className="button ghost small" type="button" onClick={() => void load()}>
              Refresh
            </button>
            <button
              className="button ghost small"
              type="button"
              onClick={() => {
                void onSignOut();
              }}
            >
              Sign out
            </button>
          </div>
        </div>
      </div>

      {error && <div className="alert error">{error.message}</div>}

      {school && (
        <div className="school-meta">
          <span className={`badge status-${school.status.toLowerCase()}`}>{school.status}</span>
          {school.planCode && <span className="meta-chip">Plan: {school.planCode}</span>}
          {school.subscriptionStatus && <span className="meta-chip">Subscription: {school.subscriptionStatus}</span>}
          {school.trialEndsAt && <span className="meta-chip">Trial ends: {formatDate(school.trialEndsAt)}</span>}
          {school.currentPeriodEnd && school.status !== 'TRIAL' && (
            <span className="meta-chip">Period ends: {formatDate(school.currentPeriodEnd)}</span>
          )}
          <Link className="meta-link" to={`/schools/${school.slug}`}>
            View public school page →
          </Link>
        </div>
      )}

      {dashboard && (
        <div className="stat-grid">
          <article className="stat-card accent">
            <span>Active learners</span>
            <strong>{dashboard.activeLearners}</strong>
          </article>
          <article className="stat-card">
            <span>Active team members</span>
            <strong>{dashboard.activeTeamMembers}</strong>
          </article>
          <article className="stat-card">
            <span>School status</span>
            <strong className="stat-text">{dashboard.schoolStatus}</strong>
          </article>
          <article className="stat-card">
            <span>Your role</span>
            <strong className="stat-text">{dashboard.roleCode.replace('_', ' ')}</strong>
          </article>
        </div>
      )}

      <div className="toolbar">
        <button type="button" className={`pill ${tab === 'learners' ? 'active' : ''}`} onClick={() => setTab('learners')}>
          Learners
        </button>
        <button type="button" className={`pill ${tab === 'attendance' ? 'active' : ''}`} onClick={() => setTab('attendance')}>
          Attendance
        </button>
        <button type="button" className={`pill ${tab === 'academics' ? 'active' : ''}`} onClick={() => setTab('academics')}>
          Academics
        </button>
        <button type="button" className={`pill ${tab === 'assessments' ? 'active' : ''}`} onClick={() => setTab('assessments')}>
          Assessments
        </button>
        <button type="button" className={`pill ${tab === 'reports' ? 'active' : ''}`} onClick={() => setTab('reports')}>
          Reports
        </button>
        <button type="button" className={`pill ${tab === 'guardians' ? 'active' : ''}`} onClick={() => setTab('guardians')}>
          Guardians
        </button>
        <button type="button" className={`pill ${tab === 'staff' ? 'active' : ''}`} onClick={() => setTab('staff')}>
          Staff
        </button>
        <button type="button" className={`pill ${tab === 'fees' ? 'active' : ''}`} onClick={() => setTab('fees')}>
          Fees
        </button>
      </div>

      {tab === 'attendance' && (
        <AttendancePanel
          schoolId={schoolId}
          learners={learners}
          canManage={dashboard ? ['SCHOOL_ADMIN', 'TEACHER', 'HEADTEACHER'].includes(dashboard.roleCode) : false}
        />
      )}

      {tab === 'academics' && (
        <AcademicsPanel schoolId={schoolId} canManage={dashboard?.roleCode === 'SCHOOL_ADMIN'} />
      )}

      {tab === 'assessments' && (
        <AssessmentsPanel
          schoolId={schoolId}
          learners={learners}
          canManage={dashboard ? ['SCHOOL_ADMIN', 'TEACHER'].includes(dashboard.roleCode) : false}
          canApprove={dashboard?.roleCode === 'SCHOOL_ADMIN'}
        />
      )}

      {tab === 'reports' && <ReportsPanel schoolId={schoolId} learners={learners} />}

      {tab === 'guardians' && (
        <GuardiansPanel
          schoolId={schoolId}
          learners={learners}
          canManage={dashboard?.roleCode === 'SCHOOL_ADMIN'}
        />
      )}

      {tab === 'fees' && (
        <FeesPanel
          schoolId={schoolId}
          learners={learners}
          canManage={dashboard ? ['SCHOOL_ADMIN', 'BURSAR'].includes(dashboard.roleCode) : false}
        />
      )}

      {tab === 'staff' && (
        <StaffPanel
          schoolId={schoolId}
          canManage={dashboard?.roleCode === 'SCHOOL_ADMIN'}
          currentUserId={session.userId}
        />
      )}

      {tab === 'learners' && (
      <div className="split-grid">
        <div className="panel inset">
          <div className="eyebrow">Admissions</div>
          <h2>Add a learner</h2>
          {canAddLearners ? (
            <form className="stack-form" onSubmit={handleAddLearner}>
              {formError && <div className="alert error">{formError}</div>}
              {formSuccess && <div className="alert success">{formSuccess}</div>}
              <label className="field">
                <span>Admission number</span>
                <input
                  value={admissionNumber}
                  onChange={(event) => setAdmissionNumber(event.target.value)}
                  placeholder="e.g. ADM-001"
                  required
                  maxLength={40}
                />
              </label>
              <div className="two-col">
                <label className="field">
                  <span>First name</span>
                  <input
                    value={firstName}
                    onChange={(event) => setFirstName(event.target.value)}
                    required
                    maxLength={80}
                  />
                </label>
                <label className="field">
                  <span>Last name</span>
                  <input
                    value={lastName}
                    onChange={(event) => setLastName(event.target.value)}
                    required
                    maxLength={80}
                  />
                </label>
              </div>
              <button className="button primary" type="submit" disabled={saving}>
                {saving ? 'Saving…' : 'Add learner'}
              </button>
            </form>
          ) : (
            <p className="muted">Only school administrators and teachers can add learners.</p>
          )}
        </div>

        <div className="panel inset">
          <div className="eyebrow">Learner register</div>
          <h2>Learners ({learners.length})</h2>
          {loading ? (
            <p className="muted">Loading learners…</p>
          ) : learners.length === 0 ? (
            <p className="muted">No learners yet. Add the first learner to get started.</p>
          ) : (
            <div className="table-wrap compact">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Admission</th>
                    <th>Name</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {learners.map((learner) => (
                    <tr key={learner.id}>
                      <td>{learner.admissionNumber}</td>
                      <td>
                        {learner.firstName} {learner.lastName}
                      </td>
                      <td>
                        <span className="badge status-active">{learner.status}</span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
      )}
    </section>
  );
}
