import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { ApiError, type StaffMember } from '@ramobo/shared';
import { api } from '../api';

interface Props {
  schoolId: string;
  canManage: boolean;
  currentUserId: string;
}

const ROLES = ['SCHOOL_ADMIN', 'HEADTEACHER', 'TEACHER', 'BURSAR'];

const ROLE_LABELS: Record<string, string> = {
  SCHOOL_ADMIN: 'School Admin',
  HEADTEACHER: 'Headteacher',
  TEACHER: 'Teacher',
  BURSAR: 'Bursar',
};

export default function StaffPanel({ schoolId, canManage, currentUserId }: Props) {
  const [staff, setStaff] = useState<StaffMember[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [roleDrafts, setRoleDrafts] = useState<Record<string, string>>({});

  const [email, setEmail] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [roleCode, setRoleCode] = useState('TEACHER');
  const [inviting, setInviting] = useState(false);
  const [temporaryPassword, setTemporaryPassword] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const loaded = await api.getStaff(schoolId);
      setStaff(loaded);
      setRoleDrafts(Object.fromEntries(loaded.map((member) => [member.membershipId, member.roleCode])));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not load staff.');
    } finally {
      setLoading(false);
    }
  }, [schoolId]);

  useEffect(() => {
    void load();
  }, [schoolId]);

  async function invite(event: FormEvent) {
    event.preventDefault();
    setInviting(true);
    setError(null);
    setSuccess(null);
    setTemporaryPassword(null);
    try {
      const result = await api.inviteStaff({ email, displayName, roleCode }, schoolId);
      setSuccess(`${result.staff.displayName} added as ${ROLE_LABELS[result.staff.roleCode] ?? result.staff.roleCode}.`);
      setTemporaryPassword(result.temporaryPassword);
      setEmail('');
      setDisplayName('');
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not add the staff member.');
    } finally {
      setInviting(false);
    }
  }

  async function saveRole(member: StaffMember) {
    const nextRole = roleDrafts[member.membershipId];
    if (!nextRole || nextRole === member.roleCode) return;
    setError(null);
    setSuccess(null);
    try {
      await api.changeStaffRole(member.membershipId, nextRole, schoolId);
      setSuccess(`${member.displayName} is now ${ROLE_LABELS[nextRole] ?? nextRole}.`);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not change the role.');
    }
  }

  async function toggleStatus(member: StaffMember) {
    setError(null);
    setSuccess(null);
    try {
      const nextStatus = member.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
      await api.changeStaffStatus(member.membershipId, nextStatus, schoolId);
      setSuccess(`${member.displayName} is now ${nextStatus.toLowerCase()}.`);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not change access.');
    }
  }

  if (loading) {
    return <p className="muted">Loading staff…</p>;
  }

  return (
    <div className="stack-sections">
      {error && <div className="alert error">{error}</div>}
      {success && <div className="alert success">{success}</div>}
      {temporaryPassword && (
        <div className="alert success">
          Temporary password: <code>{temporaryPassword}</code> — share it with the staff member securely.
          They should change it after signing in.
        </div>
      )}

      <div className="panel inset">
        <div className="eyebrow">Team</div>
        <h2>Staff & roles ({staff.length})</h2>
        {staff.length === 0 ? (
          <p className="muted">No staff members yet.</p>
        ) : (
          <div className="table-wrap compact">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {staff.map((member) => {
                  const isSelf = member.userId === currentUserId;
                  return (
                    <tr key={member.membershipId}>
                      <td>
                        <strong>{member.displayName}</strong>
                        {isSelf && <div className="sub">You</div>}
                      </td>
                      <td>{member.email}</td>
                      <td>
                        {canManage && !isSelf ? (
                          <div className="inline-actions">
                            <select
                              value={roleDrafts[member.membershipId] ?? member.roleCode}
                              onChange={(event) =>
                                setRoleDrafts((current) => ({
                                  ...current,
                                  [member.membershipId]: event.target.value,
                                }))
                              }
                              aria-label={`Role for ${member.displayName}`}
                            >
                              {ROLES.map((role) => (
                                <option key={role} value={role}>
                                  {ROLE_LABELS[role]}
                                </option>
                              ))}
                            </select>
                            <button
                              className="button ghost small"
                              type="button"
                              onClick={() => void saveRole(member)}
                              disabled={(roleDrafts[member.membershipId] ?? member.roleCode) === member.roleCode}
                            >
                              Save
                            </button>
                          </div>
                        ) : (
                          ROLE_LABELS[member.roleCode] ?? member.roleCode
                        )}
                      </td>
                      <td>
                        <span className={`badge status-${member.status === 'ACTIVE' ? 'active' : 'suspended'}`}>
                          {member.status}
                        </span>
                      </td>
                      <td>
                        {canManage && !isSelf && (
                          <button
                            className={`button small ${member.status === 'ACTIVE' ? 'ghost danger' : 'primary'}`}
                            type="button"
                            onClick={() => void toggleStatus(member)}
                          >
                            {member.status === 'ACTIVE' ? 'Suspend' : 'Reactivate'}
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {canManage && (
        <div className="panel inset">
          <div className="eyebrow">Add staff</div>
          <h2>Invite a team member</h2>
          <form className="stack-form" onSubmit={invite}>
            <div className="two-col">
              <label className="field">
                <span>Full name</span>
                <input value={displayName} onChange={(event) => setDisplayName(event.target.value)} required maxLength={160} />
              </label>
              <label className="field">
                <span>Email</span>
                <input type="email" value={email} onChange={(event) => setEmail(event.target.value)} required maxLength={160} />
              </label>
              <label className="field">
                <span>Role</span>
                <select value={roleCode} onChange={(event) => setRoleCode(event.target.value)}>
                  {ROLES.map((role) => (
                    <option key={role} value={role}>
                      {ROLE_LABELS[role]}
                    </option>
                  ))}
                </select>
              </label>
            </div>
            <button className="button primary small" type="submit" disabled={inviting}>
              {inviting ? 'Adding…' : 'Add staff member'}
            </button>
          </form>
        </div>
      )}
    </div>
  );
}
