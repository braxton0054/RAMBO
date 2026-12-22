import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  ApiError,
  PLATFORM_ROLE_LABELS,
  canManagePlatform,
  formatKes,
  type PlatformSummary,
  type PlanAdmin,
  type SchoolAdminView,
  type User,
} from '@ramobo/shared';
import { api } from '../api';
import { Link, navigate } from '../router';

interface Props {
  session: User | null;
  authReady: boolean;
  onSignOut: () => Promise<void>;
}

type View = 'overview' | 'schools' | 'plans';

const VIEW_TITLES: Record<View, { title: string; subtitle: string }> = {
  overview: { title: 'Overview', subtitle: 'A snapshot of schools, trials and subscriptions.' },
  schools: { title: 'Schools', subtitle: 'Approve registrations and manage school access.' },
  plans: { title: 'Plans & pricing', subtitle: 'The subscription plans schools can choose from.' },
};

const FILTERS = [
  { code: 'PENDING', label: 'Pending approvals' },
  { code: '', label: 'All schools' },
  { code: 'TRIAL', label: 'Trials' },
  { code: 'ACTIVE', label: 'Active' },
  { code: 'SUSPENDED', label: 'Suspended' },
];

const STATUS_ORDER = ['PENDING', 'TRIAL', 'ACTIVE', 'RESTRICTED', 'SUSPENDED', 'ARCHIVED', 'REJECTED'];

function formatDate(value: string | null) {
  if (!value) return '—';
  return new Date(value).toLocaleDateString('en-KE', { day: 'numeric', month: 'short', year: 'numeric' });
}

function statusLabel(status: string) {
  return status.charAt(0) + status.slice(1).toLowerCase();
}

function NavIcon({ name }: { name: View }) {
  if (name === 'overview') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true" width="18" height="18">
        <path fill="currentColor" d="M3 3h8v8H3V3Zm10 0h8v5h-8V3ZM3 13h8v8H3v-8Zm10-3h8v11h-8V10Z" />
      </svg>
    );
  }
  if (name === 'schools') {
    return (
      <svg viewBox="0 0 24 24" aria-hidden="true" width="18" height="18">
        <path fill="currentColor" d="M12 3 2 8v2h20V8L12 3ZM4 12v7H2v2h20v-2h-2v-7h-2v7h-3v-7h-2v7h-3v-7H6v7H4v-7H4Z" />
      </svg>
    );
  }
  return (
    <svg viewBox="0 0 24 24" aria-hidden="true" width="18" height="18">
      <path fill="currentColor" d="M21 11.2V4h-7.2L2 16l5 5L21 11.2ZM17.5 6a1.5 1.5 0 1 1 0 3 1.5 1.5 0 0 1 0-3Z" />
    </svg>
  );
}

function StatIcon({ name }: { name: 'schools' | 'pending' | 'trials' | 'active' | 'suspended' | 'plans' }) {
  const paths: Record<string, string> = {
    schools: 'M12 3 2 8v2h20V8L12 3ZM4 12v7H2v2h20v-2h-2v-7h-2v7h-3v-7h-2v7H6v-7H4Z',
    pending: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20Zm1 10.6 4 2.3-1 1.7-5-2.9V6h2v6.6Z',
    trials: 'M13 2 4 14h6l-1 8 9-12h-6l1-8Z',
    active: 'M9 16.2 4.8 12l-1.4 1.4L9 19 21 7l-1.4-1.4L9 16.2Z',
    suspended: 'M6 5h4v14H6V5Zm8 0h4v14h-4V5Z',
    plans: 'M21 11.2V4h-7.2L2 16l5 5L21 11.2ZM17.5 6a1.5 1.5 0 1 1 0 3 1.5 1.5 0 0 1 0-3Z',
  };
  return (
    <span className="stat-icon">
      <svg viewBox="0 0 24 24" aria-hidden="true" width="17" height="17">
        <path fill="currentColor" d={paths[name]} />
      </svg>
    </span>
  );
}

function initials(name: string) {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase())
    .join('');
}

export default function PlatformPage({ session, authReady, onSignOut }: Props) {
  const [view, setView] = useState<View>('overview');
  const [filter, setFilter] = useState('PENDING');
  const [summary, setSummary] = useState<PlatformSummary | null>(null);
  const [schools, setSchools] = useState<SchoolAdminView[]>([]);
  const [plans, setPlans] = useState<PlanAdmin[]>([]);
  const [planChoice, setPlanChoice] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [editingPlan, setEditingPlan] = useState<PlanAdmin | null>(null);
  const [planCode, setPlanCode] = useState('');
  const [planName, setPlanName] = useState('');
  const [planDescription, setPlanDescription] = useState('');
  const [planMonthly, setPlanMonthly] = useState('0');
  const [planQuarterly, setPlanQuarterly] = useState('0');
  const [planAnnual, setPlanAnnual] = useState('0');
  const [planActive, setPlanActive] = useState(true);
  const [planSort, setPlanSort] = useState(0);
  const [planBusy, setPlanBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [summaryData, schoolsData, plansData] = await Promise.all([
        api.getPlatformSummary(),
        api.getPlatformSchools(filter || undefined),
        api.getPlatformPlans(),
      ]);
      setSummary(summaryData);
      setSchools(schoolsData);
      setPlans(plansData);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not load platform data.');
    } finally {
      setLoading(false);
    }
  }, [filter]);

  useEffect(() => {
    if (!authReady) return;
    if (!session) {
      navigate('/login');
      return;
    }
    if (session.platformRole) {
      void load();
    }
  }, [authReady, session, load]);

  async function runAction(school: SchoolAdminView, action: 'approve' | 'reject' | 'suspend' | 'reactivate') {
    if (action === 'reject' && !window.confirm(`Reject the registration from ${school.name}?`)) return;
    if (action === 'suspend' && !window.confirm(`Suspend ${school.name}? School users will lose access until reactivated.`)) return;
    setBusyId(school.id);
    setError(null);
    setSuccess(null);
    try {
      if (action === 'approve') {
        const chosenPlan = planChoice[school.id] ?? activePlans[0]?.code;
        if (!chosenPlan) {
          setError('Create an active subscription plan first.');
          return;
        }
        await api.approveSchool(school.id, chosenPlan);
        setSuccess(`${school.name} approved. A three-month trial has started.`);
      } else if (action === 'reject') {
        await api.rejectSchool(school.id);
        setSuccess(`${school.name} registration rejected.`);
      } else if (action === 'suspend') {
        await api.suspendSchool(school.id);
        setSuccess(`${school.name} suspended.`);
      } else {
        await api.reactivateSchool(school.id);
        setSuccess(`${school.name} reactivated.`);
      }
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Action failed. Please try again.');
    } finally {
      setBusyId(null);
    }
  }

  function resetPlanForm() {
    setEditingPlan(null);
    setPlanCode('');
    setPlanName('');
    setPlanDescription('');
    setPlanMonthly('0');
    setPlanQuarterly('0');
    setPlanAnnual('0');
    setPlanActive(true);
    setPlanSort(0);
  }

  function editPlan(plan: PlanAdmin) {
    setEditingPlan(plan);
    setPlanCode(plan.code);
    setPlanName(plan.name);
    setPlanDescription(plan.description);
    setPlanMonthly(String(plan.monthlyPriceKes));
    setPlanQuarterly(String(plan.quarterlyPriceKes));
    setPlanAnnual(String(plan.annualPriceKes));
    setPlanActive(plan.active);
    setPlanSort(plan.sortOrder);
    setError(null);
    setSuccess(null);
  }

  async function submitPlan(event: FormEvent) {
    event.preventDefault();
    setPlanBusy(true);
    setError(null);
    setSuccess(null);
    const payload = {
      name: planName,
      description: planDescription,
      monthlyPriceKes: Number(planMonthly),
      quarterlyPriceKes: Number(planQuarterly),
      annualPriceKes: Number(planAnnual),
      active: planActive,
      sortOrder: Number(planSort),
    };
    try {
      if (editingPlan) {
        await api.updatePlan(editingPlan.code, payload);
        setSuccess(`Plan ${editingPlan.code} updated.`);
      } else {
        await api.createPlan({ code: planCode, ...payload });
        setSuccess(`Plan ${planCode.toUpperCase()} created.`);
      }
      resetPlanForm();
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save the plan.');
    } finally {
      setPlanBusy(false);
    }
  }

  if (!authReady) {
    return <section className="panel">Loading platform console…</section>;
  }

  if (!session) {
    return (
      <section className="panel narrow">
        <h1>Platform console</h1>
        <p className="lead">Sign in with a platform staff account to continue.</p>
        <Link className="button primary" to="/login">
          Sign in
        </Link>
      </section>
    );
  }

  if (!session.platformRole) {
    return (
      <section className="panel narrow">
        <h1>Platform access required</h1>
        <p className="lead">This console is only available to RAMOBO platform staff.</p>
        <div className="hero-actions">
          <Link className="button primary" to="/app">
            Go to school workspace
          </Link>
          <Link className="button ghost" to="/">
            Home
          </Link>
        </div>
      </section>
    );
  }

  const activePlans = plans.filter((plan) => plan.active);
  const canManage = canManagePlatform(session.platformRole);
  const statusCounts = summary?.schoolsByStatus ?? {};
  const maxStatusCount = Math.max(1, ...STATUS_ORDER.map((status) => statusCounts[status] ?? 0));
  const pending = summary?.pendingApprovals ?? 0;
  const firstName = session.displayName.split(' ')[0];

  return (
    <div className="console-layout">
      <aside className="console-sidebar">
        <Link className="sidebar-brand" to="/">
          <img src="/ramobo-logo.svg" alt="RAMOBO logo" width={34} height={34} />
          <div>
            <strong>RAMOBO</strong>
            <span>Platform console</span>
          </div>
        </Link>
        <nav className="sidebar-nav" aria-label="Platform">
          {(['overview', 'schools', 'plans'] as View[]).map((item) => (
            <button
              key={item}
              type="button"
              className={view === item ? 'active' : ''}
              onClick={() => setView(item)}
            >
              <span className="nav-label">
                <NavIcon name={item} />
                {VIEW_TITLES[item].title}
              </span>
              {item === 'schools' && pending > 0 && <span className="nav-badge">{pending}</span>}
            </button>
          ))}
        </nav>
        <div className="sidebar-foot">
          <div className="sidebar-user">
            <span className="avatar">{initials(session.displayName)}</span>
            <div>
              <strong>{session.displayName}</strong>
              <span>{PLATFORM_ROLE_LABELS[session.platformRole] ?? session.platformRole}</span>
            </div>
          </div>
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
      </aside>

      <div className="console-main">
        <header className="console-topbar">
          <div>
            <h1>{VIEW_TITLES[view].title}</h1>
            <p className="sub">{VIEW_TITLES[view].subtitle}</p>
          </div>
          <div className="inline-actions">
            <button className="button ghost small" type="button" onClick={() => void load()}>
              Refresh
            </button>
          </div>
        </header>

        {error && <div className="alert error">{error}</div>}
        {success && <div className="alert success">{success}</div>}

        {view === 'overview' && (
          <>
            <section className="welcome-card">
              <div>
                <div className="eyebrow">Platform overview</div>
                <h2>Welcome back, {firstName}</h2>
                <p className="sub">
                  {pending > 0
                    ? `${pending} school registration${pending === 1 ? '' : 's'} waiting for your approval.`
                    : 'No pending registrations right now.'}
                </p>
              </div>
              <div className="hero-actions">
                <button className="button primary small" type="button" onClick={() => setView('schools')}>
                  Review schools
                </button>
                <button className="button ghost small" type="button" onClick={() => setView('plans')}>
                  Manage plans
                </button>
              </div>
            </section>

            <div className="stat-grid">
              <article className="stat-card">
                <div className="stat-top">
                  <span>Total schools</span>
                  <StatIcon name="schools" />
                </div>
                <strong>{summary?.totalSchools ?? 0}</strong>
              </article>
              <article className="stat-card accent">
                <div className="stat-top">
                  <span>Pending approvals</span>
                  <StatIcon name="pending" />
                </div>
                <strong>{pending}</strong>
              </article>
              <article className="stat-card">
                <div className="stat-top">
                  <span>Active trials</span>
                  <StatIcon name="trials" />
                </div>
                <strong>{summary?.activeTrials ?? 0}</strong>
              </article>
              <article className="stat-card">
                <div className="stat-top">
                  <span>Active schools</span>
                  <StatIcon name="active" />
                </div>
                <strong>{summary?.activeSchools ?? 0}</strong>
              </article>
              <article className="stat-card">
                <div className="stat-top">
                  <span>Suspended</span>
                  <StatIcon name="suspended" />
                </div>
                <strong>{summary?.suspendedSchools ?? 0}</strong>
              </article>
              <article className="stat-card">
                <div className="stat-top">
                  <span>Active plans</span>
                  <StatIcon name="plans" />
                </div>
                <strong>{activePlans.length}</strong>
              </article>
            </div>

            <div className="split-grid">
              <div className="panel inset">
                <div className="eyebrow">Distribution</div>
                <h2>Schools by status</h2>
                {summary && summary.totalSchools === 0 ? (
                  <p className="muted">No schools registered yet.</p>
                ) : (
                  <ul className="bar-chart">
                    {STATUS_ORDER.map((status) => {
                      const count = statusCounts[status] ?? 0;
                      return (
                        <li key={status}>
                          <span className={`bar-label status-dot-${status.toLowerCase()}`}>{statusLabel(status)}</span>
                          <div className="bar-track">
                            <div
                              className={`bar-fill status-fill-${status.toLowerCase()}`}
                              style={{ width: `${Math.max(2, (count / maxStatusCount) * 100)}%` }}
                            />
                          </div>
                          <strong>{count}</strong>
                        </li>
                      );
                    })}
                  </ul>
                )}
              </div>

              <div className="panel inset">
                <div className="eyebrow">Latest</div>
                <h2>Recent registrations</h2>
                {schools.length === 0 ? (
                  <div className="empty-state">
                    <p className="muted">No school has registered yet.</p>
                    <Link className="button ghost small" to="/register">
                      Open the registration page
                    </Link>
                  </div>
                ) : (
                  <ul className="activity-list">
                    {schools.slice(0, 6).map((school) => (
                      <li key={school.id}>
                        <div>
                          <strong>{school.name}</strong>
                          <div className="sub">
                            {school.county ?? 'Kenya'} · registered {formatDate(school.createdAt)}
                          </div>
                        </div>
                        <span className={`badge status-${school.status.toLowerCase()}`}>{school.status}</span>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </div>
          </>
        )}

        {view === 'schools' && (
          <>
            <div className="toolbar">
              {FILTERS.map((item) => (
                <button
                  key={item.code || 'ALL'}
                  type="button"
                  className={`pill ${filter === item.code ? 'active' : ''}`}
                  onClick={() => setFilter(item.code)}
                >
                  {item.label}
                </button>
              ))}
            </div>

            <div className="table-wrap">
              {loading ? (
                <p className="muted">Loading schools…</p>
              ) : schools.length === 0 ? (
                <p className="muted">No schools match this filter.</p>
              ) : (
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>School</th>
                      <th>Contact</th>
                      <th>Status</th>
                      <th>Plan</th>
                      <th>Key dates</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {schools.map((school) => {
                      const selectedPlan = planChoice[school.id] ?? activePlans[0]?.code ?? '';
                      const busy = busyId === school.id;
                      return (
                        <tr key={school.id}>
                          <td>
                            <strong>{school.name}</strong>
                            <div className="sub">
                              /schools/{school.slug}
                              {school.registrationNumber ? ` · ${school.registrationNumber}` : ''}
                            </div>
                          </td>
                          <td>
                            <div>{school.contactPerson}</div>
                            <div className="sub">{school.email}</div>
                            <div className="sub">
                              {school.phone} · {school.county}
                            </div>
                          </td>
                          <td>
                            <span className={`badge status-${school.status.toLowerCase()}`}>{school.status}</span>
                          </td>
                          <td>
                            {school.planCode ? (
                              <>
                                <div>{school.planCode}</div>
                                <div className="sub">{school.subscriptionStatus}</div>
                              </>
                            ) : (
                              <span className="sub">Not assigned</span>
                            )}
                          </td>
                          <td>
                            <div className="sub">Registered {formatDate(school.createdAt)}</div>
                            {school.trialEndsAt && <div className="sub">Trial ends {formatDate(school.trialEndsAt)}</div>}
                            {school.currentPeriodEnd && school.status !== 'PENDING' && (
                              <div className="sub">Period ends {formatDate(school.currentPeriodEnd)}</div>
                            )}
                          </td>
                          <td>
                            {school.status === 'PENDING' && canManage && (
                              <div className="row-actions">
                                {activePlans.length > 0 ? (
                                  <select
                                    value={selectedPlan}
                                    onChange={(event) =>
                                      setPlanChoice((current) => ({ ...current, [school.id]: event.target.value }))
                                    }
                                    aria-label={`Plan for ${school.name}`}
                                  >
                                    {activePlans.map((plan) => (
                                      <option key={plan.code} value={plan.code}>
                                        {plan.name} · {formatKes(plan.monthlyPriceKes)}/mo
                                      </option>
                                    ))}
                                  </select>
                                ) : (
                                  <span className="sub">Create a plan first</span>
                                )}
                                <button
                                  className="button primary small"
                                  type="button"
                                  disabled={busy || !selectedPlan}
                                  onClick={() => void runAction(school, 'approve')}
                                >
                                  {busy ? 'Working…' : 'Approve'}
                                </button>
                                <button
                                  className="button ghost small danger"
                                  type="button"
                                  disabled={busy}
                                  onClick={() => void runAction(school, 'reject')}
                                >
                                  Reject
                                </button>
                              </div>
                            )}
                            {school.status !== 'PENDING' && canManage && (
                              <div className="row-actions">
                                {['TRIAL', 'ACTIVE', 'RESTRICTED'].includes(school.status) && (
                                  <button
                                    className="button ghost small danger"
                                    type="button"
                                    disabled={busy}
                                    onClick={() => void runAction(school, 'suspend')}
                                  >
                                    Suspend
                                  </button>
                                )}
                                {['SUSPENDED', 'RESTRICTED'].includes(school.status) && (
                                  <button
                                    className="button primary small"
                                    type="button"
                                    disabled={busy}
                                    onClick={() => void runAction(school, 'reactivate')}
                                  >
                                    Reactivate
                                  </button>
                                )}
                              </div>
                            )}
                            {!canManage && <span className="sub">Read only</span>}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              )}
            </div>
          </>
        )}

        {view === 'plans' && (
          <>
            <div className="panel inset">
              <div className="eyebrow">Subscription plans</div>
              <h2>Plans &amp; pricing</h2>
              {plans.length === 0 ? (
                <p className="muted">No plans configured. Create the first plan before approving schools.</p>
              ) : (
                <div className="table-wrap compact">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Code</th>
                        <th>Name</th>
                        <th>Monthly</th>
                        <th>Quarterly</th>
                        <th>Annual</th>
                        <th>Status</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {plans.map((plan) => (
                        <tr key={plan.code}>
                          <td>
                            <strong>{plan.code}</strong>
                            <div className="sub">{plan.description}</div>
                          </td>
                          <td>{plan.name}</td>
                          <td>{formatKes(plan.monthlyPriceKes)}</td>
                          <td>{formatKes(plan.quarterlyPriceKes)}</td>
                          <td>{formatKes(plan.annualPriceKes)}</td>
                          <td>
                            <span className={`badge ${plan.active ? 'status-active' : 'status-archived'}`}>
                              {plan.active ? 'ACTIVE' : 'INACTIVE'}
                            </span>
                          </td>
                          <td>
                            {canManage && (
                              <button className="button ghost small" type="button" onClick={() => editPlan(plan)}>
                                Edit
                              </button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              {canManage && (
                <form className="stack-form" onSubmit={submitPlan}>
                  <h3>{editingPlan ? `Edit ${editingPlan.code}` : 'New plan'}</h3>
                  <div className="two-col">
                    <label className="field">
                      <span>Code</span>
                      <input
                        value={planCode}
                        onChange={(event) => setPlanCode(event.target.value.toUpperCase())}
                        placeholder="STANDARD"
                        required
                        maxLength={30}
                        disabled={editingPlan !== null}
                      />
                    </label>
                    <label className="field">
                      <span>Name</span>
                      <input value={planName} onChange={(event) => setPlanName(event.target.value)} required maxLength={80} />
                    </label>
                  </div>
                  <label className="field">
                    <span>Description</span>
                    <textarea
                      value={planDescription}
                      onChange={(event) => setPlanDescription(event.target.value)}
                      rows={2}
                      required
                      maxLength={500}
                    />
                  </label>
                  <div className="two-col">
                    <label className="field">
                      <span>Monthly (KES)</span>
                      <input type="number" min={0} step="0.01" value={planMonthly} onChange={(event) => setPlanMonthly(event.target.value)} required />
                    </label>
                    <label className="field">
                      <span>Quarterly (KES)</span>
                      <input type="number" min={0} step="0.01" value={planQuarterly} onChange={(event) => setPlanQuarterly(event.target.value)} required />
                    </label>
                    <label className="field">
                      <span>Annual (KES)</span>
                      <input type="number" min={0} step="0.01" value={planAnnual} onChange={(event) => setPlanAnnual(event.target.value)} required />
                    </label>
                    <label className="field">
                      <span>Sort order</span>
                      <input type="number" min={0} value={planSort} onChange={(event) => setPlanSort(Number(event.target.value))} />
                    </label>
                  </div>
                  <label className="checkbox">
                    <input type="checkbox" checked={planActive} onChange={(event) => setPlanActive(event.target.checked)} />
                    Active (visible to schools)
                  </label>
                  <div className="inline-actions">
                    <button className="button primary small" type="submit" disabled={planBusy}>
                      {planBusy ? 'Saving…' : editingPlan ? 'Save plan' : 'Create plan'}
                    </button>
                    {editingPlan && (
                      <button className="button ghost small" type="button" onClick={resetPlanForm}>
                        Cancel
                      </button>
                    )}
                  </div>
                </form>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
}
