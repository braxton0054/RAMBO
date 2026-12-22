import { useCallback, useEffect, useState } from 'react';
import { ApiError, type AttendanceDay, type AttendanceStatus, type Learner } from '@ramobo/shared';
import { api } from '../api';

interface Props {
  schoolId: string;
  learners: Learner[];
  canManage: boolean;
}

const STATUSES: AttendanceStatus[] = ['PRESENT', 'ABSENT', 'LATE', 'EXCUSED'];

const STATUS_LABELS: Record<AttendanceStatus, string> = {
  PRESENT: 'Present',
  ABSENT: 'Absent',
  LATE: 'Late',
  EXCUSED: 'Excused',
};

function today(): string {
  return new Date().toISOString().slice(0, 10);
}

interface Draft {
  status: AttendanceStatus;
  note: string;
}

export default function AttendancePanel({ schoolId, learners, canManage }: Props) {
  const [date, setDate] = useState(today());
  const [day, setDay] = useState<AttendanceDay | null>(null);
  const [drafts, setDrafts] = useState<Record<string, Draft>>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const load = useCallback(
    async (targetDate: string) => {
      setLoading(true);
      setError(null);
      setSuccess(null);
      try {
        const loaded = await api.getAttendance(targetDate, schoolId);
        setDay(loaded);
        const next: Record<string, Draft> = {};
        for (const learner of learners) {
          const existing = loaded.entries.find((entry) => entry.learnerId === learner.id);
          next[learner.id] = {
            status: (existing?.status as AttendanceStatus) ?? 'PRESENT',
            note: existing?.note ?? '',
          };
        }
        setDrafts(next);
      } catch (err) {
        setError(err instanceof ApiError ? err.message : 'Could not load attendance.');
      } finally {
        setLoading(false);
      }
    },
    [schoolId, learners],
  );

  useEffect(() => {
    void load(date);
  }, [date, load]);

  function setAll(status: AttendanceStatus) {
    setDrafts((current) =>
      Object.fromEntries(Object.entries(current).map(([id, draft]) => [id, { ...draft, status }])),
    );
  }

  async function save() {
    if (learners.length === 0) return;
    setSaving(true);
    setError(null);
    setSuccess(null);
    try {
      const entries = learners.map((learner) => ({
        learnerId: learner.id,
        status: drafts[learner.id]?.status ?? 'PRESENT',
        note: drafts[learner.id]?.note || null,
      }));
      const saved = await api.recordAttendance(date, entries, schoolId);
      setDay(saved);
      setSuccess(`Attendance saved for ${saved.recorded} learner${saved.recorded === 1 ? '' : 's'}.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save attendance.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="stack-sections">
      {error && <div className="alert error">{error}</div>}
      {success && <div className="alert success">{success}</div>}

      <div className="panel inset">
        <div className="workspace-head">
          <div>
            <div className="eyebrow">Attendance</div>
            <h2>Daily register</h2>
          </div>
          <label className="field" style={{ maxWidth: 220 }}>
            <span>Date</span>
            <input
              type="date"
              value={date}
              max={today()}
              onChange={(event) => setDate(event.target.value)}
            />
          </label>
        </div>

        {day && (
          <div className="school-meta">
            <span className="meta-chip">Recorded: {day.recorded}</span>
            <span className="meta-chip">Present/Late: {day.present}</span>
            <span className="meta-chip">Absent: {day.absent}</span>
            <span className="meta-chip">Excused: {day.excused}</span>
          </div>
        )}

        {canManage && (
          <div className="toolbar">
            {STATUSES.map((status) => (
              <button
                key={status}
                type="button"
                className="pill"
                onClick={() => setAll(status)}
                disabled={learners.length === 0}
              >
                Mark all {STATUS_LABELS[status].toLowerCase()}
              </button>
            ))}
          </div>
        )}

        {loading ? (
          <p className="muted">Loading register…</p>
        ) : learners.length === 0 ? (
          <p className="muted">Add learners first.</p>
        ) : (
          <div className="table-wrap compact">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Learner</th>
                  <th>Admission</th>
                  <th>Status</th>
                  <th>Note</th>
                </tr>
              </thead>
              <tbody>
                {learners.map((learner) => {
                  const draft = drafts[learner.id] ?? { status: 'PRESENT' as AttendanceStatus, note: '' };
                  return (
                    <tr key={learner.id}>
                      <td>
                        {learner.firstName} {learner.lastName}
                      </td>
                      <td>{learner.admissionNumber}</td>
                      <td>
                        <select
                          value={draft.status}
                          disabled={!canManage}
                          onChange={(event) =>
                            setDrafts((current) => ({
                              ...current,
                              [learner.id]: { ...draft, status: event.target.value as AttendanceStatus },
                            }))
                          }
                        >
                          {STATUSES.map((status) => (
                            <option key={status} value={status}>
                              {STATUS_LABELS[status]}
                            </option>
                          ))}
                        </select>
                      </td>
                      <td>
                        <input
                          value={draft.note}
                          disabled={!canManage}
                          maxLength={200}
                          onChange={(event) =>
                            setDrafts((current) => ({
                              ...current,
                              [learner.id]: { ...draft, note: event.target.value },
                            }))
                          }
                        />
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {canManage && learners.length > 0 && (
          <div className="hero-actions">
            <button className="button primary small" type="button" onClick={() => void save()} disabled={saving}>
              {saving ? 'Saving…' : 'Save attendance'}
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
