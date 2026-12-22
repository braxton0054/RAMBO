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

const FILTERS = [
  { code: 'PENDING', label: 'Pending approvals' },
  { code: '', label: 'All schools' },
  { code: 'TRIAL', label: 'Trials' },
  { code: 'ACTIVE', label: 'Active' },
  { code: 'SUSPENDED', label: 'Suspended' },
];

function formatDate(value: string | null) {
  if (!value) return '—';
  return new Date(value).toLocaleDateString('en-KE', { day: 'numeric', month: 'short', year: 'numeric' });
}

export default function PlatformPage({ session, authReady, onSignOut }: Props) {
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

  const activePlans = plans.filter((plan) => plan.active);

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

  return (
    <section className="workspace">
      <div className="workspace-head">
        <div>
          <div className="eyebrow">Platform console</div>
          <h1>Schools & subscriptions</h1>
          <p className="lead">
            Approved schools get a three-month trial on the single main domain. There are no school
            subdomains to provision.
          </p>
        </div>
        <div className="workspace-user">
          <span>
            {session.displayName} · {PLATFORM_ROLE_LABELS[session.platformRole] ?? session.platformRole}
          </span>
          <div className="inline-actions">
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

      {summary && (
        <div className="stat-grid">
          <article className="stat-card">
            <span>Total schools</span>
            <strong>{summary.totalSchools}</strong>
          </article>
          <article className="stat-card accent">
            <span>Pending approvals</span>
            <strong>{summary.pendingApprovals}</strong>
          </article>
          <article className="stat-card">
            <span>Active trials</span>
            <strong>{summary.activeTrials}</strong>
          </article>
          <article className="stat-card">
            <span>Active schools</span>
            <strong>{summary.activeSchools}</strong>
          </article>
          <article className="stat-card">
            <span>Suspended</span>
            <strong>{summary.suspendedSchools}</strong>
          </article>
        </div>
      )}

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

      {error && <div className="alert error">{error}</div>}
      {success && <div className="alert success">{success}</div>}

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
                      {school.status === 'PENDING' && school.planCode == null && (
                        <div className="sub">Trial starts on approval</div>
                      )}
                      {school.trialEndsAt && <div className="sub">Trial ends {formatDate(school.trialEndsAt)}</div>}
                      {school.currentPeriodEnd && school.status !== 'PENDING' && (
                        <div className="sub">Period ends {formatDate(school.currentPeriodEnd)}</div>
                      )}
                    </td>
                    <td>
                      {school.status === 'PENDING' && canManagePlatform(session.platformRole) && (
                        <div className="row-actions">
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
                      {school.status !== 'PENDING' && canManagePlatform(session.platformRole) && (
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
                      {!canManagePlatform(session.platformRole) && <span className="sub">Read only</span>}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        )}
      </div>

      <div className="panel inset plans-panel">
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
                      {canManagePlatform(session.platformRole) && (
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

        {canManagePlatform(session.platformRole) && (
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
    </section>
  );
}
