import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  ApiError,
  type AcademicYear,
  type Assessment,
  type AssessmentDetail,
  type CbcLevel,
  type Learner,
  type LearningArea,
  type SchoolClass,
} from '@ramobo/shared';
import { api } from '../api';

interface Props {
  schoolId: string;
  learners: Learner[];
  canManage: boolean;
  canApprove: boolean;
}

const LEVELS: CbcLevel[] = ['EE', 'ME', 'AE', 'BE'];
const TYPES = ['FORMATIVE', 'SUMMATIVE', 'CAT', 'EXAM', 'PROJECT'];

interface DraftResult {
  score: string;
  level: CbcLevel | '';
  comment: string;
}

function levelForScore(score: number, maxScore: number): CbcLevel | '' {
  if (maxScore <= 0) return '';
  const percent = (score / maxScore) * 100;
  if (percent >= 80) return 'EE';
  if (percent >= 65) return 'ME';
  if (percent >= 50) return 'AE';
  return 'BE';
}

export default function AssessmentsPanel({ schoolId, learners, canManage, canApprove }: Props) {
  const [years, setYears] = useState<AcademicYear[]>([]);
  const [classes, setClasses] = useState<SchoolClass[]>([]);
  const [areas, setAreas] = useState<LearningArea[]>([]);
  const [assessments, setAssessments] = useState<Assessment[]>([]);
  const [selected, setSelected] = useState<AssessmentDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [termId, setTermId] = useState('');
  const [classId, setClassId] = useState('');
  const [areaId, setAreaId] = useState('');
  const [name, setName] = useState('');
  const [assessmentType, setAssessmentType] = useState('FORMATIVE');
  const [maxScore, setMaxScore] = useState(100);

  const [drafts, setDrafts] = useState<Record<string, DraftResult>>({});
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [loadedYears, loadedClasses, loadedAreas, loadedAssessments] = await Promise.all([
        api.getAcademicYears(schoolId),
        api.getClasses(schoolId),
        api.getLearningAreas(schoolId),
        api.getAssessments(schoolId),
      ]);
      setYears(loadedYears);
      setClasses(loadedClasses);
      setAreas(loadedAreas);
      setAssessments(loadedAssessments);
      const terms = loadedYears.flatMap((year) => year.terms);
      if (terms.length > 0 && !termId) setTermId(terms[0].id);
      if (loadedClasses.length > 0 && !classId) setClassId(loadedClasses[0].id);
      if (loadedAreas.length > 0 && !areaId) setAreaId(loadedAreas[0].id);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not load assessments.');
    } finally {
      setLoading(false);
    }
  }, [schoolId]);

  useEffect(() => {
    void load();
  }, [schoolId]);

  async function openAssessment(id: string) {
    setError(null);
    setSuccess(null);
    try {
      const detail = await api.getAssessment(id, schoolId);
      setSelected(detail);
      const nextDrafts: Record<string, DraftResult> = {};
      for (const learner of learners) {
        const existing = detail.results.find((result) => result.learnerId === learner.id);
        nextDrafts[learner.id] = {
          score: existing?.score != null ? String(existing.score) : '',
          level: existing?.level ?? '',
          comment: existing?.comment ?? '',
        };
      }
      setDrafts(nextDrafts);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not load the assessment.');
    }
  }

  async function createAssessment(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setSuccess(null);
    try {
      const created = await api.createAssessment(
        { termId, classId, learningAreaId: areaId, name, assessmentType, maxScore },
        schoolId,
      );
      setSuccess(`Assessment "${created.name}" created.`);
      setName('');
      await load();
      await openAssessment(created.id);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not create the assessment.');
    }
  }

  async function saveResults() {
    if (!selected) return;
    setSaving(true);
    setError(null);
    setSuccess(null);
    try {
      const payload = learners
        .map((learner) => {
          const draft = drafts[learner.id];
          if (!draft || (draft.score === '' && draft.level === '' && draft.comment === '')) return null;
          return {
            learnerId: learner.id,
            score: draft.score === '' ? null : Number(draft.score),
            level: draft.level === '' ? null : draft.level,
            comment: draft.comment === '' ? null : draft.comment,
          };
        })
        .filter((item): item is NonNullable<typeof item> => item !== null);
      if (payload.length === 0) {
        setError('Enter at least one score before saving.');
        return;
      }
      const detail = await api.recordAssessmentResults(selected.assessment.id, payload, schoolId);
      setSelected(detail);
      setSuccess('Results saved.');
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save the results.');
    } finally {
      setSaving(false);
    }
  }

  async function transition(action: 'submit' | 'approve' | 'publish') {
    if (!selected) return;
    setError(null);
    setSuccess(null);
    try {
      if (action === 'submit') await api.submitAssessment(selected.assessment.id, schoolId);
      if (action === 'approve') await api.approveAssessment(selected.assessment.id, schoolId);
      if (action === 'publish') await api.publishAssessment(selected.assessment.id, schoolId);
      setSuccess(`Assessment ${action === 'submit' ? 'submitted for approval' : action === 'approve' ? 'approved' : 'published'}.`);
      await load();
      await openAssessment(selected.assessment.id);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'The action could not be completed.');
    }
  }

  if (loading) {
    return <p className="muted">Loading assessments…</p>;
  }

  const terms = years.flatMap((year) => year.terms.map((term) => ({ ...term, yearName: year.name })));
  const editable = selected?.assessment.status === 'DRAFT';

  return (
    <div className="stack-sections">
      {error && <div className="alert error">{error}</div>}
      {success && <div className="alert success">{success}</div>}

      <div className="split-grid">
        <div className="panel inset">
          <div className="eyebrow">Assessments</div>
          <h2>Record book ({assessments.length})</h2>
          {assessments.length === 0 ? (
            <p className="muted">No assessments yet.</p>
          ) : (
            <ul className="item-list">
              {assessments.map((assessment) => (
                <li key={assessment.id}>
                  <div className="item-head">
                    <button className="link-button" type="button" onClick={() => void openAssessment(assessment.id)}>
                      {assessment.name}
                    </button>
                    <span className={`badge status-${assessment.status.toLowerCase()}`}>{assessment.status}</span>
                  </div>
                  <div className="sub">
                    {assessment.className} · {assessment.learningAreaName} · {assessment.termName} ·{' '}
                    {assessment.resultCount} result{assessment.resultCount === 1 ? '' : 's'}
                  </div>
                </li>
              ))}
            </ul>
          )}

          {canManage && (
            <form className="stack-form" onSubmit={createAssessment}>
              <h3>New assessment</h3>
              <label className="field">
                <span>Name</span>
                <input value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. Mathematics CAT 1" required maxLength={120} />
              </label>
              <div className="two-col">
                <label className="field">
                  <span>Term</span>
                  <select value={termId} onChange={(e) => setTermId(e.target.value)} required>
                    {terms.map((term) => (
                      <option key={term.id} value={term.id}>
                        {term.yearName} · {term.name}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="field">
                  <span>Class</span>
                  <select value={classId} onChange={(e) => setClassId(e.target.value)} required>
                    {classes.map((schoolClass) => (
                      <option key={schoolClass.id} value={schoolClass.id}>
                        {schoolClass.name}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="field">
                  <span>Learning area</span>
                  <select value={areaId} onChange={(e) => setAreaId(e.target.value)} required>
                    {areas.map((area) => (
                      <option key={area.id} value={area.id}>
                        {area.name}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="field">
                  <span>Type</span>
                  <select value={assessmentType} onChange={(e) => setAssessmentType(e.target.value)}>
                    {TYPES.map((type) => (
                      <option key={type} value={type}>
                        {type}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="field">
                  <span>Max score</span>
                  <input
                    type="number"
                    min={1}
                    value={maxScore}
                    onChange={(e) => setMaxScore(Number(e.target.value))}
                    required
                  />
                </label>
              </div>
              <button
                className="button primary small"
                type="submit"
                disabled={terms.length === 0 || classes.length === 0 || areas.length === 0}
              >
                Create assessment
              </button>
            </form>
          )}
        </div>

        <div className="panel inset">
          {!selected ? (
            <>
              <div className="eyebrow">Results</div>
              <h2>Select an assessment</h2>
              <p className="muted">Pick an assessment from the record book to enter CBC results.</p>
            </>
          ) : (
            <>
              <div className="eyebrow">Results · {selected.assessment.status}</div>
              <h2>{selected.assessment.name}</h2>
              <p className="sub">
                {selected.assessment.className} · {selected.assessment.learningAreaName} · max{' '}
                {selected.assessment.maxScore}
              </p>

              {learners.length === 0 ? (
                <p className="muted">Add learners first before recording results.</p>
              ) : (
                <div className="table-wrap compact">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Learner</th>
                        <th>Score</th>
                        <th>Level</th>
                        <th>Comment</th>
                      </tr>
                    </thead>
                    <tbody>
                      {learners.map((learner) => {
                        const draft = drafts[learner.id] ?? { score: '', level: '', comment: '' };
                        return (
                          <tr key={learner.id}>
                            <td>
                              {learner.firstName} {learner.lastName}
                              <div className="sub">{learner.admissionNumber}</div>
                            </td>
                            <td>
                              <input
                                className="score-input"
                                type="number"
                                min={0}
                                max={selected.assessment.maxScore}
                                value={draft.score}
                                disabled={!editable}
                                onChange={(e) => {
                                  const value = e.target.value;
                                  setDrafts((current) => ({
                                    ...current,
                                    [learner.id]: {
                                      ...draft,
                                      score: value,
                                      level:
                                        value === ''
                                          ? draft.level
                                          : levelForScore(Number(value), selected.assessment.maxScore),
                                    },
                                  }));
                                }}
                              />
                            </td>
                            <td>
                              <select
                                value={draft.level}
                                disabled={!editable}
                                onChange={(e) =>
                                  setDrafts((current) => ({
                                    ...current,
                                    [learner.id]: { ...draft, level: e.target.value as CbcLevel | '' },
                                  }))
                                }
                              >
                                <option value="">—</option>
                                {LEVELS.map((level) => (
                                  <option key={level} value={level}>
                                    {level}
                                  </option>
                                ))}
                              </select>
                            </td>
                            <td>
                              <input
                                value={draft.comment}
                                disabled={!editable}
                                maxLength={500}
                                onChange={(e) =>
                                  setDrafts((current) => ({
                                    ...current,
                                    [learner.id]: { ...draft, comment: e.target.value },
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

              <div className="hero-actions">
                {editable && canManage && (
                  <button className="button primary small" type="button" disabled={saving} onClick={() => void saveResults()}>
                    {saving ? 'Saving…' : 'Save results'}
                  </button>
                )}
                {selected.assessment.status === 'DRAFT' && canManage && (
                  <button className="button ghost small" type="button" onClick={() => void transition('submit')}>
                    Submit for approval
                  </button>
                )}
                {selected.assessment.status === 'SUBMITTED' && canApprove && (
                  <button className="button primary small" type="button" onClick={() => void transition('approve')}>
                    Approve
                  </button>
                )}
                {selected.assessment.status === 'APPROVED' && canApprove && (
                  <button className="button primary small" type="button" onClick={() => void transition('publish')}>
                    Publish
                  </button>
                )}
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
