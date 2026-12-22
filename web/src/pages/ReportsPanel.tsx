import { useCallback, useEffect, useState } from 'react';
import {
  ApiError,
  formatKes,
  type AcademicYear,
  type Learner,
  type ReportCard,
} from '@ramobo/shared';
import { api } from '../api';

interface Props {
  schoolId: string;
  learners: Learner[];
}

export default function ReportsPanel({ schoolId, learners }: Props) {
  const [years, setYears] = useState<AcademicYear[]>([]);
  const [learnerId, setLearnerId] = useState('');
  const [termId, setTermId] = useState('');
  const [report, setReport] = useState<ReportCard | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api
      .getAcademicYears(schoolId)
      .then((loaded) => {
        setYears(loaded);
        const firstTerm = loaded.flatMap((year) => year.terms)[0];
        if (firstTerm) setTermId(firstTerm.id);
      })
      .catch(() => undefined);
    if (learners.length > 0) setLearnerId(learners[0].id);
  }, [schoolId]);

  useEffect(() => {
    if (learners.length > 0 && !learnerId) setLearnerId(learners[0].id);
  }, [learners, learnerId]);

  const load = useCallback(async () => {
    if (!learnerId || !termId) return;
    setLoading(true);
    setError(null);
    try {
      setReport(await api.getReportCard(learnerId, termId, schoolId));
    } catch (err) {
      setReport(null);
      setError(err instanceof ApiError ? err.message : 'Could not generate the report card.');
    } finally {
      setLoading(false);
    }
  }, [learnerId, termId, schoolId]);

  const terms = years.flatMap((year) => year.terms.map((term) => ({ ...term, yearName: year.name })));

  return (
    <div className="stack-sections">
      {error && <div className="alert error">{error}</div>}

      <div className="panel inset no-print">
        <div className="eyebrow">Report cards</div>
        <h2>Term report</h2>
        <div className="two-col">
          <label className="field">
            <span>Learner</span>
            <select value={learnerId} onChange={(event) => setLearnerId(event.target.value)}>
              {learners.map((learner) => (
                <option key={learner.id} value={learner.id}>
                  {learner.firstName} {learner.lastName} ({learner.admissionNumber})
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>Term</span>
            <select value={termId} onChange={(event) => setTermId(event.target.value)}>
              {terms.map((term) => (
                <option key={term.id} value={term.id}>
                  {term.yearName} · {term.name}
                </option>
              ))}
            </select>
          </label>
        </div>
        <div className="hero-actions">
          <button
            className="button primary small"
            type="button"
            onClick={() => void load()}
            disabled={loading || !learnerId || !termId}
          >
            {loading ? 'Generating…' : 'Generate report card'}
          </button>
          {report && (
            <button className="button ghost small" type="button" onClick={() => window.print()}>
              Print
            </button>
          )}
        </div>
        {terms.length === 0 && <p className="muted">Create an academic year and term first.</p>}
      </div>

      {report && (
        <article className="report-card" style={{ borderTopColor: report.brandingColor ?? '#087E83' }}>
          <header className="report-head">
            <div className="school-identity">
              {report.schoolLogoUrl ? (
                <img className="school-logo" src={report.schoolLogoUrl} alt={`${report.schoolName} logo`} />
              ) : (
                <img className="school-logo" src="/ramobo-logo.svg" alt="RAMOBO" />
              )}
              <div>
                <h2>{report.schoolName}</h2>
                <p className="sub">
                  {report.termName} · {report.academicYearName} · {report.termStartsOn} → {report.termEndsOn}
                </p>
              </div>
            </div>
            <div className="report-title">
              <div className="eyebrow">CBC Term Report Card</div>
              <strong>{report.learnerName}</strong>
              <span className="sub">Admission {report.admissionNumber}</span>
            </div>
          </header>

          <div className="report-grid">
            {report.areas.length === 0 ? (
              <p className="muted">No published assessment results for this term yet.</p>
            ) : (
              report.areas.map((area) => (
                <section className="report-area" key={area.learningAreaId}>
                  <div className="item-head">
                    <h3>{area.learningAreaName}</h3>
                    <span className={`badge level-${(area.level ?? 'be').toLowerCase()}`}>
                      {area.level ?? '—'} · {area.averagePercent}%
                    </span>
                  </div>
                  <table className="data-table">
                    <tbody>
                      {area.assessments.map((line, index) => (
                        <tr key={`${area.learningAreaId}-${index}`}>
                          <td>{line.assessmentName}</td>
                          <td className="sub">
                            {line.score ?? '—'} / {line.maxScore ?? '—'}
                          </td>
                          <td>
                            <span className={`badge level-${(line.level ?? 'be').toLowerCase()}`}>
                              {line.level ?? '—'}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </section>
              ))
            )}
          </div>

          <div className="report-summary">
            <div>
              <span className="sub">Overall</span>
              <strong>
                {report.overallPercent}% · {report.overallLevel ?? '—'}
              </strong>
            </div>
            <div>
              <span className="sub">Attendance</span>
              <strong>
                {report.attendance.present}/{report.attendance.daysRecorded} present
              </strong>
              <span className="sub">
                Absent {report.attendance.absent} · Excused {report.attendance.excused}
              </span>
            </div>
            <div>
              <span className="sub">Fee balance</span>
              <strong>{formatKes(Math.abs(report.feesBalance))}</strong>
              <span className="sub">{report.feesBalance < 0 ? 'credit' : report.feesBalance > 0 ? 'due' : 'settled'}</span>
            </div>
          </div>

          <footer className="report-foot">
            <span className="sub">
              Generated {new Date(report.generatedAt).toLocaleString('en-KE')} · RAMOBO
            </span>
            <div className="signature">
              <span>Class teacher</span>
              <span>Headteacher</span>
            </div>
          </footer>
        </article>
      )}
    </div>
  );
}
