import { useState } from 'react';
import { Link } from 'react-router-dom';
import SkillChip from './SkillChip';
import QuestionList from './QuestionList';
import apiClient from '../api/client';
import { STAGES } from '../constants/stages';
import './EvaluationDrawer.css';

export default function EvaluationDrawer({ evaluation, onClose, onUpdated }) {
  const [notes, setNotes] = useState(evaluation?.recruiterNotes || '');
  const [status, setStatus] = useState(evaluation?.status || 'APPLIED');

  if (!evaluation) return null;

  const handleSave = async () => {
    const response = await apiClient.put(`/evaluations/${evaluation.id}`, { status, recruiterNotes: notes });
    onUpdated(response.data);
  };

  return (
    <div className="drawer-overlay" onClick={onClose}>
      <div className="drawer" onClick={(e) => e.stopPropagation()}>
        <div className="drawer-header">
          <h2>{evaluation.candidateName}</h2>
          <button className="drawer-close" onClick={onClose}>Close</button>
        </div>

        <div className="drawer-section">
          <div className="drawer-label">Job Profile</div>
          <div>{evaluation.jobProfileTitle}</div>
        </div>

        <div className="drawer-section">
          <Link className="btn btn-small" to={`/evaluations/${evaluation.id}`}>Open full profile</Link>
        </div>

        <div className="drawer-section">
          <div className="drawer-label">Matched Skills</div>
          <div>{evaluation.matchedSkills.map((s) => <SkillChip key={s} label={s} matched />)}</div>
        </div>

        {evaluation.missingSkills.length > 0 && (
          <div className="drawer-section">
            <div className="drawer-label">Missing Skills</div>
            <div>{evaluation.missingSkills.map((s) => <SkillChip key={s} label={s} matched={false} />)}</div>
          </div>
        )}

        <div className="drawer-section">
          <div className="drawer-label">Interview Questions</div>
                    <QuestionList evaluation={evaluation} onChange={onUpdated} listClassName="question-list" />
        </div>

        <div className="drawer-section">
          <label className="drawer-label" htmlFor="drawer-stage">Pipeline Stage</label>
          <select id="drawer-stage" value={status} onChange={(e) => setStatus(e.target.value)}>
            {STAGES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
        </div>

        <div className="drawer-section">
          <div className="drawer-label">Recruiter Notes</div>
          <textarea value={notes} onChange={(e) => setNotes(e.target.value)} rows={4} />
        </div>

        <button className="drawer-save" onClick={handleSave}>Save Decision</button>
      </div>
    </div>
  );
}