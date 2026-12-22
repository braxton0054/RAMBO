import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  ApiError,
  type AcademicYear,
  type LearningArea,
  type SchoolClass,
} from '@ramobo/shared';
import { api } from '../api';

interface Props {
  schoolId: string;
  canManage: boolean;
}

export default function AcademicsPanel({ schoolId, canManage }: Props) {
  const [years, setYears] = useState<AcademicYear[]>([]);
  const [classes, setClasses] = useState<SchoolClass[]>([]);
  const [areas, setAreas] = useState<LearningArea[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [yearName, setYearName] = useState(String(new Date().getFullYear()));
  const [yearStart, setYearStart] = useState('');
  const [yearEnd, setYearEnd] = useState('');
  const [termYearId, setTermYearId] = useState('');
  const [termName, setTermName] = useState('Term 1');
  const [termSequence, setTermSequence] = useState(1);
  const [termStart, setTermStart] = useState('');
  const [termEnd, setTermEnd] = useState('');
  const [className, setClassName] = useState('');
  const [classLevel, setClassLevel] = useState('');
  const [classSort, setClassSort] = useState(1);
  const [streamClassId, setStreamClassId] = useState('');
  const [streamName, setStreamName] = useState('');
  const [areaCode, setAreaCode] = useState('');
  const [areaName, setAreaName] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [loadedYears, loadedClasses, loadedAreas] = await Promise.all([
        api.getAcademicYears(schoolId),
        api.getClasses(schoolId),
        api.getLearningAreas(schoolId),
      ]);
      setYears(loadedYears);
      setClasses(loadedClasses);
      setAreas(loadedAreas);
      if (loadedYears.length > 0 && !termYearId) {
        setTermYearId(loadedYears[0].id);
      }
      if (loadedClasses.length > 0 && !streamClassId) {
        setStreamClassId(loadedClasses[0].id);
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not load academic settings.');
    } finally {
      setLoading(false);
    }
  }, [schoolId, termYearId, streamClassId]);

  useEffect(() => {
    void load();
  }, [schoolId]);

  async function run(action: () => Promise<unknown>, message: string) {
    setError(null);
    setSuccess(null);
    try {
      await action();
      setSuccess(message);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'The change could not be saved.');
    }
  }

  async function submitYear(event: FormEvent) {
    event.preventDefault();
    await run(
      () => api.createAcademicYear({ name: yearName, startsOn: yearStart, endsOn: yearEnd }, schoolId),
      `Academic year ${yearName} created.`,
    );
    setYearStart('');
    setYearEnd('');
  }

  async function submitTerm(event: FormEvent) {
    event.preventDefault();
    if (!termYearId) return;
    await run(
      () =>
        api.createTerm(
          termYearId,
          { name: termName, sequence: termSequence, startsOn: termStart, endsOn: termEnd },
          schoolId,
        ),
      `${termName} added.`,
    );
    setTermStart('');
    setTermEnd('');
  }

  async function submitClass(event: FormEvent) {
    event.preventDefault();
    await run(
      () => api.createClass({ name: className, level: classLevel || undefined, sortOrder: classSort }, schoolId),
      `Class ${className} created.`,
    );
    setClassName('');
    setClassLevel('');
  }

  async function submitStream(event: FormEvent) {
    event.preventDefault();
    if (!streamClassId) return;
    await run(
      () => api.createStream(streamClassId, { name: streamName }, schoolId),
      `Stream ${streamName} added.`,
    );
    setStreamName('');
  }

  async function submitArea(event: FormEvent) {
    event.preventDefault();
    await run(
      () => api.createLearningArea({ code: areaCode, name: areaName }, schoolId),
      `Learning area ${areaName} added.`,
    );
    setAreaCode('');
    setAreaName('');
  }

  if (loading) {
    return <p className="muted">Loading academic settings…</p>;
  }

  return (
    <div className="stack-sections">
      {error && <div className="alert error">{error}</div>}
      {success && <div className="alert success">{success}</div>}

      <div className="split-grid">
        <div className="panel inset">
          <div className="eyebrow">Academic years</div>
          <h2>Years & terms</h2>
          {years.length === 0 ? (
            <p className="muted">No academic year yet. Create your first year and its terms.</p>
          ) : (
            <ul className="item-list">
              {years.map((year) => (
                <li key={year.id}>
                  <div className="item-head">
                    <strong>{year.name}</strong>
                    <span className={`badge status-${year.status === 'OPEN' ? 'active' : 'archived'}`}>
                      {year.status}
                    </span>
                  </div>
                  <div className="sub">
                    {year.startsOn} → {year.endsOn}
                  </div>
                  {year.terms.length > 0 ? (
                    <ul className="sub-list">
                      {year.terms.map((term) => (
                        <li key={term.id}>
                          {term.sequence}. {term.name}{' '}
                          <span className="sub">
                            ({term.startsOn} → {term.endsOn})
                          </span>
                        </li>
                      ))}
                    </ul>
                  ) : (
                    <div className="sub">No terms yet</div>
                  )}
                </li>
              ))}
            </ul>
          )}

          {canManage && (
            <>
              <form className="stack-form" onSubmit={submitYear}>
                <h3>New academic year</h3>
                <div className="two-col">
                  <label className="field">
                    <span>Name</span>
                    <input value={yearName} onChange={(e) => setYearName(e.target.value)} required maxLength={40} />
                  </label>
                  <label className="field">
                    <span>Start</span>
                    <input type="date" value={yearStart} onChange={(e) => setYearStart(e.target.value)} required />
                  </label>
                  <label className="field">
                    <span>End</span>
                    <input type="date" value={yearEnd} onChange={(e) => setYearEnd(e.target.value)} required />
                  </label>
                </div>
                <button className="button primary small" type="submit">
                  Create year
                </button>
              </form>

              <form className="stack-form" onSubmit={submitTerm}>
                <h3>New term</h3>
                <label className="field">
                  <span>Academic year</span>
                  <select value={termYearId} onChange={(e) => setTermYearId(e.target.value)} required>
                    {years.map((year) => (
                      <option key={year.id} value={year.id}>
                        {year.name}
                      </option>
                    ))}
                  </select>
                </label>
                <div className="two-col">
                  <label className="field">
                    <span>Term name</span>
                    <input value={termName} onChange={(e) => setTermName(e.target.value)} required maxLength={40} />
                  </label>
                  <label className="field">
                    <span>Sequence</span>
                    <input
                      type="number"
                      min={1}
                      max={6}
                      value={termSequence}
                      onChange={(e) => setTermSequence(Number(e.target.value))}
                      required
                    />
                  </label>
                  <label className="field">
                    <span>Start</span>
                    <input type="date" value={termStart} onChange={(e) => setTermStart(e.target.value)} required />
                  </label>
                  <label className="field">
                    <span>End</span>
                    <input type="date" value={termEnd} onChange={(e) => setTermEnd(e.target.value)} required />
                  </label>
                </div>
                <button className="button primary small" type="submit" disabled={years.length === 0}>
                  Add term
                </button>
              </form>
            </>
          )}
        </div>

        <div className="panel inset">
          <div className="eyebrow">Classes & streams</div>
          <h2>Class structure</h2>
          {classes.length === 0 ? (
            <p className="muted">No classes yet.</p>
          ) : (
            <ul className="item-list">
              {classes.map((schoolClass) => (
                <li key={schoolClass.id}>
                  <div className="item-head">
                    <strong>{schoolClass.name}</strong>
                    {schoolClass.level && <span className="meta-chip">{schoolClass.level}</span>}
                  </div>
                  {schoolClass.streams.length > 0 ? (
                    <div className="sub">
                      Streams: {schoolClass.streams.map((stream) => stream.name).join(', ')}
                    </div>
                  ) : (
                    <div className="sub">No streams yet</div>
                  )}
                </li>
              ))}
            </ul>
          )}

          {canManage && (
            <>
              <form className="stack-form" onSubmit={submitClass}>
                <h3>New class</h3>
                <div className="two-col">
                  <label className="field">
                    <span>Name</span>
                    <input value={className} onChange={(e) => setClassName(e.target.value)} required maxLength={60} />
                  </label>
                  <label className="field">
                    <span>Level (optional)</span>
                    <input value={classLevel} onChange={(e) => setClassLevel(e.target.value)} maxLength={40} />
                  </label>
                  <label className="field">
                    <span>Sort order</span>
                    <input
                      type="number"
                      min={0}
                      value={classSort}
                      onChange={(e) => setClassSort(Number(e.target.value))}
                    />
                  </label>
                </div>
                <button className="button primary small" type="submit">
                  Create class
                </button>
              </form>

              <form className="stack-form" onSubmit={submitStream}>
                <h3>New stream</h3>
                <label className="field">
                  <span>Class</span>
                  <select value={streamClassId} onChange={(e) => setStreamClassId(e.target.value)} required>
                    {classes.map((schoolClass) => (
                      <option key={schoolClass.id} value={schoolClass.id}>
                        {schoolClass.name}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="field">
                  <span>Stream name</span>
                  <input value={streamName} onChange={(e) => setStreamName(e.target.value)} required maxLength={60} />
                </label>
                <button className="button primary small" type="submit" disabled={classes.length === 0}>
                  Add stream
                </button>
              </form>
            </>
          )}
        </div>
      </div>

      <div className="panel inset">
        <div className="eyebrow">CBC learning areas</div>
        <h2>Learning areas ({areas.length})</h2>
        {areas.length === 0 ? (
          <p className="muted">No learning areas yet.</p>
        ) : (
          <div className="tag-grid">
            {areas.map((area) => (
              <span className="meta-chip" key={area.id}>
                <strong>{area.code}</strong> · {area.name}
              </span>
            ))}
          </div>
        )}
        {canManage && (
          <form className="stack-form" onSubmit={submitArea}>
            <div className="two-col">
              <label className="field">
                <span>Code</span>
                <input value={areaCode} onChange={(e) => setAreaCode(e.target.value)} placeholder="MAT" required maxLength={20} />
              </label>
              <label className="field">
                <span>Name</span>
                <input value={areaName} onChange={(e) => setAreaName(e.target.value)} placeholder="Mathematics" required maxLength={120} />
              </label>
            </div>
            <button className="button primary small" type="submit">
              Add learning area
            </button>
          </form>
        )}
      </div>
    </div>
  );
}
