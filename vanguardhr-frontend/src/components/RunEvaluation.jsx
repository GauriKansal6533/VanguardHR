
import { useState } from 'react';
import apiClient from '../api/client';
import '../styles/DataPage.css';
import './RunEvaluation.css';

export default function RunEvaluation({ candidates, jobProfiles, onCreated }) {
  const [candidateId, setCandidateId] = useState('');
  const [jobProfileId, setJobProfileId] = useState('');
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');

  const handleRun = async () => {
    setMessage('');
    setBusy(true);

    try {
      await apiClient.post(
        '/evaluations',
        {
          candidateId: Number(candidateId),
          jobProfileId: Number(jobProfileId),
        },
        { timeout: 90000 }
      );

      setCandidateId('');
      setJobProfileId('');
      onCreated();
    } catch (err) {
      if (err.response && err.response.status === 409) {
        setMessage(
          'This candidate has already been evaluated for that job profile.'
        );
      } else if (err.code === 'ECONNABORTED') {
        setMessage(
          'The evaluation is taking too long. Check the backend log for a Gemini error.'
        );
      } else {
        setMessage(
          'The evaluation could not be completed. Check that the backend is running.'
        );
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="run-eval">
      <div className="run-eval-title">Run Evaluation</div>

      <div className="run-eval-controls">
        <select
          value={candidateId}
          onChange={(e) => setCandidateId(e.target.value)}
        >
          <option value="">Select candidate</option>
          {candidates.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>

        <select
          value={jobProfileId}
          onChange={(e) => setJobProfileId(e.target.value)}
        >
          <option value="">Select job profile</option>
          {jobProfiles.map((j) => (
            <option key={j.id} value={j.id}>
              {j.title}
            </option>
          ))}
        </select>

        <button
          className="btn btn-primary"
          disabled={busy || !candidateId || !jobProfileId}
          onClick={handleRun}
        >
          {busy ? 'Evaluating, please wait' : 'Run Evaluation'}
        </button>
      </div>

      {message && (
        <div className="form-error run-eval-message">
          {message}
        </div>
      )}
    </div>
  );
}