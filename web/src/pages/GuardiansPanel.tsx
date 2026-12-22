import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { ApiError, type Guardian, type Learner } from '@ramobo/shared';
import { api } from '../api';

interface Props {
  schoolId: string;
  learners: Learner[];
  canManage: boolean;
}

const RELATIONSHIPS = ['MOTHER', 'FATHER', 'GUARDIAN', 'SIBLING', 'OTHER'];

export default function GuardiansPanel({ schoolId, learners, canManage }: Props) {
  const [guardians, setGuardians] = useState<Guardian[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [relationship, setRelationship] = useState('GUARDIAN');

  const [linkGuardianId, setLinkGuardianId] = useState('');
  const [linkLearnerId, setLinkLearnerId] = useState('');
  const [linkRelationship, setLinkRelationship] = useState('GUARDIAN');
  const [linkPrimary, setLinkPrimary] = useState(false);
  const [linkPickup, setLinkPickup] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const loaded = await api.getGuardians(schoolId);
      setGuardians(loaded);
      if (loaded.length > 0 && !linkGuardianId) {
        setLinkGuardianId(loaded[0].id);
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not load guardians.');
    } finally {
      setLoading(false);
    }
  }, [schoolId]);

  useEffect(() => {
    void load();
  }, [schoolId]);

  useEffect(() => {
    if (learners.length > 0 && !linkLearnerId) {
      setLinkLearnerId(learners[0].id);
    }
  }, [learners, linkLearnerId]);

  async function submitGuardian(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setSuccess(null);
    try {
      await api.createGuardian({ firstName, lastName, phone, email, relationship }, schoolId);
      setSuccess(`Guardian ${firstName} ${lastName} added.`);
      setFirstName('');
      setLastName('');
      setPhone('');
      setEmail('');
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not add the guardian.');
    }
  }

  async function submitLink(event: FormEvent) {
    event.preventDefault();
    if (!linkGuardianId || !linkLearnerId) return;
    setError(null);
    setSuccess(null);
    try {
      await api.linkGuardian(
        linkLearnerId,
        { guardianId: linkGuardianId, relationship: linkRelationship, isPrimary: linkPrimary, canPickup: linkPickup },
        schoolId,
      );
      setSuccess('Guardian linked to learner.');
      setLinkPrimary(false);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not link the guardian.');
    }
  }

  if (loading) {
    return <p className="muted">Loading guardians…</p>;
  }

  return (
    <div className="stack-sections">
      {error && <div className="alert error">{error}</div>}
      {success && <div className="alert success">{success}</div>}

      <div className="panel inset">
        <div className="eyebrow">Guardians & parents</div>
        <h2>Guardian directory ({guardians.length})</h2>
        {guardians.length === 0 ? (
          <p className="muted">No guardians yet.</p>
        ) : (
          <ul className="item-list">
            {guardians.map((guardian) => (
              <li key={guardian.id}>
                <div className="item-head">
                  <strong>
                    {guardian.firstName} {guardian.lastName}
                  </strong>
                  <span className="meta-chip">{guardian.relationship}</span>
                </div>
                <div className="sub">
                  {guardian.phone ?? 'No phone'} · {guardian.email ?? 'No email'}
                </div>
                {guardian.learners.length > 0 ? (
                  <ul className="sub-list">
                    {guardian.learners.map((link) => (
                      <li key={link.learnerId}>
                        {link.learnerName}
                        {link.admissionNumber ? ` (${link.admissionNumber})` : ''} · {link.relationship}
                        {link.isPrimary ? ' · primary' : ''}
                        {link.canPickup ? ' · can pick up' : ''}
                      </li>
                    ))}
                  </ul>
                ) : (
                  <div className="sub">Not linked to a learner yet</div>
                )}
              </li>
            ))}
          </ul>
        )}
      </div>

      {canManage && (
        <div className="split-grid">
          <div className="panel inset">
            <div className="eyebrow">New guardian</div>
            <h2>Add a guardian</h2>
            <form className="stack-form" onSubmit={submitGuardian}>
              <div className="two-col">
                <label className="field">
                  <span>First name</span>
                  <input value={firstName} onChange={(e) => setFirstName(e.target.value)} required maxLength={80} />
                </label>
                <label className="field">
                  <span>Last name</span>
                  <input value={lastName} onChange={(e) => setLastName(e.target.value)} required maxLength={80} />
                </label>
              </div>
              <label className="field">
                <span>Phone</span>
                <input value={phone} onChange={(e) => setPhone(e.target.value)} maxLength={30} />
              </label>
              <label className="field">
                <span>Email</span>
                <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} maxLength={160} />
              </label>
              <label className="field">
                <span>Relationship</span>
                <select value={relationship} onChange={(e) => setRelationship(e.target.value)}>
                  {RELATIONSHIPS.map((option) => (
                    <option key={option} value={option}>
                      {option}
                    </option>
                  ))}
                </select>
              </label>
              <button className="button primary small" type="submit">
                Add guardian
              </button>
            </form>
          </div>

          <div className="panel inset">
            <div className="eyebrow">Link guardian</div>
            <h2>Attach to a learner</h2>
            <form className="stack-form" onSubmit={submitLink}>
              <label className="field">
                <span>Learner</span>
                <select value={linkLearnerId} onChange={(e) => setLinkLearnerId(e.target.value)} required>
                  {learners.map((learner) => (
                    <option key={learner.id} value={learner.id}>
                      {learner.firstName} {learner.lastName} ({learner.admissionNumber})
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span>Guardian</span>
                <select value={linkGuardianId} onChange={(e) => setLinkGuardianId(e.target.value)} required>
                  {guardians.map((guardian) => (
                    <option key={guardian.id} value={guardian.id}>
                      {guardian.firstName} {guardian.lastName}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span>Relationship</span>
                <select value={linkRelationship} onChange={(e) => setLinkRelationship(e.target.value)}>
                  {RELATIONSHIPS.map((option) => (
                    <option key={option} value={option}>
                      {option}
                    </option>
                  ))}
                </select>
              </label>
              <label className="checkbox">
                <input type="checkbox" checked={linkPrimary} onChange={(e) => setLinkPrimary(e.target.checked)} />
                Primary guardian
              </label>
              <label className="checkbox">
                <input type="checkbox" checked={linkPickup} onChange={(e) => setLinkPickup(e.target.checked)} />
                Allowed to pick up learner
              </label>
              <button
                className="button primary small"
                type="submit"
                disabled={learners.length === 0 || guardians.length === 0}
              >
                Link guardian
              </button>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
