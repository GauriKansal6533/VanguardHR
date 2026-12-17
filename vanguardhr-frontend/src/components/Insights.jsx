import { useState } from 'react';
import apiClient from '../api/client';
import './Insights.css';

function Lines({ items }) {
  if (!items || items.length === 0) return <p className="insight-note">None listed.</p>;
  return (
    <ul className="insight-list">
      {items.map((item, index) => <li key={index}>{item}</li>)}
    </ul>
  );
}

// Shows the AI insights for one evaluation, or the state they are in, with a button to write them.
export default function Insights({ evaluation, onChange }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const status = evaluation.insightsStatus;

  const generate = async () => {
    setError('');
    setBusy(true);
    try {
      const response = await apiClient.post(`/evaluations/${evaluation.id}/insights`);
      onChange?.(response.data);
    } catch (err) {
      setError(err.response?.data?.message ?? 'The insights could not be started. Try again.');
    } finally {
      setBusy(false);
    }
  };

  if (status === 'PENDING') {
    return (
      <p className="insight-note">
        Writing insights. A notification will appear when they are ready.
      </p>
    );
  }

  if (status === 'READY') {
    return (
      <div>
        <p className="insight-summary">{evaluation.insightSummary}</p>

        <div className="insight-title">Strengths</div>
        <Lines items={evaluation.insightStrengths} />

        <div className="insight-title">Points to verify</div>
        <Lines items={evaluation.insightRisks} />

        {evaluation.insightStandout && (
          <>
            <div className="insight-title">What stands out</div>
            <p className="insight-text">{evaluation.insightStandout}</p>
          </>
        )}

        <p className="insight-note">
          Written by an AI model from the resume text only. Check it before relying on it.
        </p>
        <button type="button" className="btn btn-small" disabled={busy} onClick={generate}>
          {busy ? 'Starting again' : 'Write again'}
        </button>
        {error && <p className="insight-note">{error}</p>}
      </div>
    );
  }

  return (
    <div>
      <p className="insight-note">
        {status === 'FAILED'
          ? 'The insights could not be written.'
          : 'Insights have not been written yet. They give a short summary, strengths, and points to verify in the interview.'}
      </p>
      <button type="button" className="btn btn-primary btn-small" disabled={busy} onClick={generate}>
        {busy ? 'Starting' : status === 'FAILED' ? 'Try again' : 'Generate insights'}
      </button>
      {error && <p className="insight-note">{error}</p>}
    </div>
  );
}