import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import apiClient from '../api/client';
import { stageLabel } from '../constants/stages';
import { useEventVersion } from '../notifications/NotificationContext';
import '../styles/DataPage.css';
import './Compare.css';

function percent(value) {
  return Math.round((value ?? 0) * 100);
}

function Lines({ items }) {
  if (!items || items.length === 0) return <span className="cmp-muted">None listed</span>;
  return (
    <ul className="cmp-lines">
      {items.map((item, index) => <li key={index}>{item}</li>)}
    </ul>
  );
}

function InsightCell({ evaluation, kind, busy, onGenerate }) {
  const status = evaluation.insightsStatus;

  if (status === 'READY') {
    if (kind === 'summary') return <p className="cmp-text">{evaluation.insightSummary}</p>;
    if (kind === 'strengths') return <Lines items={evaluation.insightStrengths} />;
    if (kind === 'risks') return <Lines items={evaluation.insightRisks} />;
    return <p className="cmp-text">{evaluation.insightStandout}</p>;
  }

  if (kind !== 'summary') return <span className="cmp-muted">Not available</span>;
  if (status === 'PENDING') return <span className="cmp-muted">Writing insights</span>;

  return (
    <div>
      <p className="cmp-muted">{status === 'FAILED' ? 'The insights failed.' : 'Not written yet.'}</p>
      <button type="button" className="btn btn-small" disabled={busy} onClick={() => onGenerate(evaluation)}>
        {status === 'FAILED' ? 'Try again' : 'Generate'}
      </button>
    </div>
  );
}

export default function Compare() {
  const [searchParams] = useSearchParams();
  const eventVersion = useEventVersion();
  const [evaluations, setEvaluations] = useState(null);
  const [loadError, setLoadError] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');

  const idsParam = searchParams.get('ids') ?? '';

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get('/evaluations');
        if (!ignore) setEvaluations(response.data);
      } catch {
        if (!ignore) setLoadError(true);
      }
    }
    load();
    return () => { ignore = true; };
  }, [eventVersion]);

  const selected = useMemo(() => {
    if (!evaluations) return [];
    return idsParam
      .split(',')
      .map(Number)
      .filter(Boolean)
      .slice(0, 4)
      .map((id) => evaluations.find((e) => e.id === id))
      .filter(Boolean);
  }, [evaluations, idsParam]);

  // Every required skill across the chosen candidates, the most common first.
  const skills = useMemo(() => {
    const counts = new Map();
    selected.forEach((e) => [...e.matchedSkills, ...e.missingSkills].forEach((s) => {
      if (!counts.has(s)) counts.set(s, 0);
    }));
    selected.forEach((e) => e.matchedSkills.forEach((s) => counts.set(s, counts.get(s) + 1)));
    return [...counts.entries()].sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]));
  }, [selected]);

  const updateEvaluation = (updated) => {
    setEvaluations((prev) => prev.map((e) => (e.id === updated.id ? updated : e)));
  };

  const generateOne = async (evaluation) => {
    setMessage('');
    setBusy(true);
    try {
      const response = await apiClient.post(`/evaluations/${evaluation.id}/insights`);
      updateEvaluation(response.data);
    } catch (err) {
      setMessage(err.response?.data?.message ?? 'The insights could not be started.');
    } finally {
      setBusy(false);
    }
  };

  const missing = selected.filter((e) => e.insightsStatus === 'NONE' || e.insightsStatus === 'FAILED');

  const generateMissing = async () => {
    setMessage('');
    setBusy(true);
    for (const evaluation of missing) {
      try {
        const response = await apiClient.post(`/evaluations/${evaluation.id}/insights`);
        updateEvaluation(response.data);
      } catch (err) {
        setMessage(err.response?.data?.message ?? 'Some insights could not be started.');
      }
    }
    setBusy(false);
  };

  if (loadError) {
    return <p className="empty-note">The comparison could not be loaded. Check that the backend is running.</p>;
  }
  if (!evaluations) {
    return <p className="empty-note">Loading comparison.</p>;
  }
  if (selected.length < 2) {
    return (
      <div>
        <h1>Compare candidates</h1>
        <p className="page-note">Choose at least two candidates on the Dashboard first.</p>
        <p style={{ marginTop: 16 }}><Link className="btn" to="/dashboard">Back to Dashboard</Link></p>
      </div>
    );
  }

  const bestScore = Math.max(...selected.map((e) => e.matchScore));
  const columns = selected.length;

  return (
    <div>
      <div className="detail-crumbs">
        <Link to="/dashboard">Dashboard</Link> / Compare
      </div>

      <div className="page-head">
        <div>
          <h1>Compare candidates</h1>
          <p className="page-note">{selected[0].jobProfileTitle}, {columns} candidates side by side</p>
        </div>
        {missing.length > 0 && (
          <button type="button" className="btn btn-primary" disabled={busy} onClick={generateMissing}>
            {busy ? 'Starting' : `Generate missing insights (${missing.length})`}
          </button>
        )}
      </div>

      {message && <div className="form-error" role="alert">{message}</div>}

      <div className="cmp-scroll">
        <table className="cmp-table">
          <thead>
            <tr>
              <th className="cmp-label" scope="col"><span className="visually-hidden">Measure</span></th>
              {selected.map((e) => (
                <th key={e.id} scope="col" className={'cmp-head' + (e.matchScore === bestScore ? ' cmp-best' : '')}>
                  <Link className="cmp-name" to={`/evaluations/${e.id}`}>{e.candidateName}</Link>
                  <div className="cmp-sub">
                    <span className={'status-tag status-' + e.status.toLowerCase()}>{stageLabel(e.status)}</span>
                    {e.matchScore === bestScore && <span className="cmp-top">Top match</span>}
                  </div>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            <tr>
              <th scope="row" className="cmp-label">Overall match</th>
              {selected.map((e) => (
                <td key={e.id} className={e.matchScore === bestScore ? 'cmp-best' : ''}>
                  <div className="cmp-score">{percent(e.matchScore)}%</div>
                  <div className="bar-track"><div className="bar-fill" style={{ width: `${percent(e.matchScore)}%` }} /></div>
                </td>
              ))}
            </tr>
            <tr>
              <th scope="row" className="cmp-label">Text similarity</th>
              {selected.map((e) => (
                <td key={e.id}>
                  <div className="cmp-number">{percent(e.textSimilarity)}%</div>
                  <div className="bar-track"><div className="bar-fill" style={{ width: `${percent(e.textSimilarity)}%` }} /></div>
                </td>
              ))}
            </tr>
            <tr>
              <th scope="row" className="cmp-label">Skill coverage</th>
              {selected.map((e) => (
                <td key={e.id}>
                  <div className="cmp-number">{percent(e.skillCoverage)}%</div>
                  <div className="bar-track"><div className="bar-fill" style={{ width: `${percent(e.skillCoverage)}%` }} /></div>
                </td>
              ))}
            </tr>

            <tr className="cmp-section"><th colSpan={columns + 1}>Required skills</th></tr>
            {skills.map(([skill, count]) => (
              <tr key={skill}>
                <th scope="row" className="cmp-label">
                  {skill}
                  {count > 0 && count < columns && <span className="cmp-diff">Differentiator</span>}
                </th>
                {selected.map((e) => {
                  const has = e.matchedSkills.includes(skill);
                  return (
                    <td key={e.id}>
                      <span className={'cmp-skill ' + (has ? 'cmp-has' : 'cmp-lacks')}>{has ? 'Has it' : 'Missing'}</span>
                    </td>
                  );
                })}
              </tr>
            ))}

            <tr className="cmp-section"><th colSpan={columns + 1}>AI insights</th></tr>
            {[
              ['summary', 'Summary'],
              ['strengths', 'Strengths'],
              ['risks', 'Points to verify'],
              ['standout', 'What stands out'],
            ].map(([kind, label]) => (
              <tr key={kind}>
                <th scope="row" className="cmp-label">{label}</th>
                {selected.map((e) => (
                  <td key={e.id}>
                    <InsightCell evaluation={e} kind={kind} busy={busy} onGenerate={generateOne} />
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <p className="import-note" style={{ marginTop: 14 }}>
        Insights are written by an AI model from each resume only. Check them before relying on them.
      </p>
    </div>
  );
}