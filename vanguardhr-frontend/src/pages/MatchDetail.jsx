import { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import apiClient from '../api/client';
import ActivityFeed from '../components/ActivityFeed';
import CommunicationPanel from '../components/CommunicationPanel';
import ScorecardCard from '../components/ScorecardCard';
import Insights from '../components/Insights';
import QuestionList from '../components/QuestionList';
import ScoreRing from '../components/ScoreRing';
import SkillChip from '../components/SkillChip';
import { STAGES, stageLabel } from '../constants/stages';
import { useEventVersion } from '../notifications/NotificationContext';
import '../styles/DataPage.css';
import './MatchDetail.css';

const RESUME_PREVIEW_CHARS = 420;

function percent(value) {
  return Math.round((value ?? 0) * 100);
}

function points(value, weight) {
  return ((value ?? 0) * (weight ?? 0) * 100).toFixed(1);
}

function initials(name) {
  if (name.startsWith('Candidate #')) return name.slice(11);
  return name
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('');
}

function formatDate(iso) {
  return new Date(iso).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' });
}

// Based on skill coverage, which is the easiest number to explain to a recruiter.
function nextStep(coverage) {
  if (coverage >= 0.8) {
    return { label: 'Strong match', text: 'Covers most of the required skills. Consider shortlisting and moving to an interview.' };
  }
  if (coverage >= 0.5) {
    return { label: 'Partial match', text: 'Covers about half of the required skills or more. Review the missing skills before deciding.' };
  }
  return { label: 'Weak match', text: 'Covers fewer than half of the required skills for this role.' };
}

function BreakdownRow({ title, note, value, weight }) {
  return (
    <div>
      <div className="breakdown-head">
        <div>
          <div className="breakdown-title">{title}</div>
          <div className="breakdown-note">{note}</div>
        </div>
        <div className="breakdown-value">{percent(value)}%</div>
      </div>
      <div className="bar-track">
        <div className="bar-fill" style={{ width: `${percent(value)}%` }} />
      </div>
      <div className="breakdown-foot">
        Weight {Math.round((weight ?? 0) * 100)}%, adds {points(value, weight)} points to the final score
      </div>
    </div>
  );
}

function MatchDetailView({ id }) {
  const [evaluations, setEvaluations] = useState(null);
  const [candidate, setCandidate] = useState(null);
  const [loadError, setLoadError] = useState(false);
  const [statusDraft, setStatusDraft] = useState(null);
  const [notesDraft, setNotesDraft] = useState(null);
  const [saveMessage, setSaveMessage] = useState('');
  const [showResume, setShowResume] = useState(false);
  const eventVersion = useEventVersion();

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

  const evaluation = evaluations?.find((e) => String(e.id) === id);
  const candidateId = evaluation?.candidateId;

  useEffect(() => {
    if (!candidateId) return undefined;
    let ignore = false;
    async function loadCandidate() {
      try {
        const response = await apiClient.get(`/candidates/${candidateId}`);
        if (!ignore) setCandidate(response.data);
      } catch {
        // The page still works without the resume text.
      }
    }
    loadCandidate();
    return () => { ignore = true; };
  }, [candidateId]);

  const peers = useMemo(() => {
    if (!evaluation || !evaluations) return [];
    return evaluations
      .filter((e) => e.jobProfileId === evaluation.jobProfileId)
      .sort((a, b) => b.matchScore - a.matchScore);
  }, [evaluation, evaluations]);

  if (loadError) {
    return <p className="empty-note">This evaluation could not be loaded. Check that the backend is running.</p>;
  }
  if (!evaluations) {
    return <p className="empty-note">Loading evaluation.</p>;
  }
  if (!evaluation) {
    return (
      <div>
        <h1>Evaluation not found</h1>
        <p className="page-note">It may have been deleted, or it belongs to another organization.</p>
        <p style={{ marginTop: 16 }}><Link className="btn" to="/dashboard">Back to Dashboard</Link></p>
      </div>
    );
  }

  const updateEvaluation = (updated) => {
    setEvaluations((prev) => prev.map((e) => (e.id === updated.id ? updated : e)));
  };

  const currentStatus = statusDraft ?? evaluation.status;
  const currentNotes = notesDraft ?? evaluation.recruiterNotes ?? '';
  const changed = currentStatus !== evaluation.status || currentNotes !== (evaluation.recruiterNotes ?? '');

  const matched = evaluation.matchedSkills ?? [];
  const missing = evaluation.missingSkills ?? [];
  const rank = peers.findIndex((e) => e.id === evaluation.id) + 1;
  const others = peers.filter((e) => e.id !== evaluation.id).slice(0, 5);
  const step = nextStep(evaluation.skillCoverage ?? 0);
  const compareIds = [evaluation.id, ...others.slice(0, 2).map((e) => e.id)].join(',');

  const resume = candidate?.resumeText ?? '';
  const resumeShown = (showResume || resume.length <= RESUME_PREVIEW_CHARS)
    ? resume
    : resume.slice(0, RESUME_PREVIEW_CHARS) + '...';

  const handleSave = async () => {
    setSaveMessage('');
    try {
      const response = await apiClient.put(`/evaluations/${evaluation.id}`, {
        status: currentStatus,
        recruiterNotes: currentNotes,
      });
      updateEvaluation(response.data);
      setStatusDraft(null);
      setNotesDraft(null);
      setSaveMessage('Decision saved.');
    } catch {
      setSaveMessage('The decision could not be saved. Try again.');
    }
  };

  return (
    <div>
      <div className="detail-crumbs">
        <Link to="/dashboard">Dashboard</Link> / {evaluation.candidateName}
      </div>

      <div className="detail-head">
        <div>
          <h1>{evaluation.candidateName}</h1>
          <p className="page-note">{evaluation.jobProfileTitle}</p>
        </div>
        <span className={'status-tag status-' + evaluation.status.toLowerCase()}>{stageLabel(evaluation.status)}</span>
      </div>

      <div className="detail-grid">
        <div className="detail-main">
          <section className="detail-card">
            <div className="profile-top">
              <div className="profile-monogram">{initials(evaluation.candidateName)}</div>
              <div>
                <h2 className="profile-name">{evaluation.candidateName}</h2>
                <div className="profile-meta">{candidate?.email ?? ''}</div>
                <div className="profile-meta">Evaluated on {formatDate(evaluation.createdAt)}</div>
              </div>
            </div>
            {resume && (
              <>
                <p className="resume-text">{resumeShown}</p>
                {resume.length > RESUME_PREVIEW_CHARS && (
                  <button type="button" className="link-button" onClick={() => setShowResume((v) => !v)}>
                    {showResume ? 'Show less' : 'Show full resume'}
                  </button>
                )}
              </>
            )}
          </section>

          <section className="detail-card">
            <div className="detail-label">Overall match</div>
            <div className="score-section">
              <ScoreRing value={evaluation.matchScore} />
              <div className="score-breakdown">
                <BreakdownRow
                  title="Text similarity"
                  note="How closely the resume wording matches the job description (TF-IDF cosine)"
                  value={evaluation.textSimilarity}
                  weight={evaluation.textWeight}
                />
                <BreakdownRow
                  title="Skill coverage"
                  note={`${matched.length} of ${matched.length + missing.length} required skills found in the resume`}
                  value={evaluation.skillCoverage}
                  weight={evaluation.skillWeight}
                />
              </div>
            </div>
          </section>

          <section className="detail-card">
            <div className="detail-label">Required skills</div>
            <div>
              {matched.map((s) => <SkillChip key={s} label={s} matched />)}
              {missing.map((s) => <SkillChip key={s} label={s} matched={false} />)}
            </div>
          </section>

          <section className="detail-card">
            <div className="detail-label">AI insights</div>
            <Insights evaluation={evaluation} onChange={updateEvaluation} />
          </section>

          <section className="detail-card">
            <div className="detail-label">Suggested interview questions</div>
            <QuestionList evaluation={evaluation} listClassName="detail-questions" onChange={updateEvaluation} />
          </section>
        </div>

        <aside className="detail-side">
          <section className="detail-card">
            <div className="detail-label">Communication</div>
            <CommunicationPanel candidateId={evaluation.candidateId} />
          </section>

          <section className="detail-card">
            <div className="detail-label">Interview scorecard</div>
            <ScorecardCard evaluationId={evaluation.id} />
          </section>
          <section className="detail-card">
            <div className="detail-label">Why this score</div>
            <ul className="plain-list">
              <li>Matches {matched.length} of {matched.length + missing.length} required skills.</li>
              {missing.length > 0 && <li>Missing: {missing.join(', ')}.</li>}
              <li>Resume text similarity to the job description is {percent(evaluation.textSimilarity)}%.</li>
              <li>Ranked {rank} of {peers.length} evaluated for this role.</li>
            </ul>
          </section>

          <section className="detail-card">
            <div className="detail-label">Suggested next step</div>
            <div className="next-step-title">{step.label}</div>
            <p className="next-step-text">{step.text}</p>
            <p className="breakdown-foot">
              A simple rule on skill coverage: 80% or more is strong, 50% to 79% is partial, below 50% is weak. It is not an AI judgment.
            </p>
          </section>

          <section className="detail-card">
            <div className="detail-label">Other candidates for this role</div>
            {others.length === 0 ? (
              <p className="page-note">No other candidates have been evaluated for this role yet.</p>
            ) : (
              <>
                {others.map((e) => (
                  <Link key={e.id} to={`/evaluations/${e.id}`} className="peer-row">
                    <span>{e.candidateName}</span>
                    <span className="peer-score">{percent(e.matchScore)}%</span>
                  </Link>
                ))}
                <p style={{ marginTop: 12 }}>
                  <Link className="btn btn-small" to={`/compare?ids=${compareIds}`}>Compare with the top candidates</Link>
                </p>
              </>
            )}
          </section>

          <section className="detail-card">
            <div className="detail-label">Activity</div>
            <ActivityFeed
              evaluationId={evaluation.id}
              version={`${evaluation.status}|${evaluation.recruiterNotes ?? ''}`}
              emptyText="No activity recorded yet."
            />
          </section>

          <section className="detail-card detail-notes">
            <div className="detail-label">Decision</div>
            <div className="status-options">
              {STAGES.map((stage) => (
                <button
                  key={stage.value}
                  type="button"
                  className={'status-option' + (currentStatus === stage.value ? ' active' : '')}
                  onClick={() => setStatusDraft(stage.value)}
                >
                  {stage.label}
                </button>
              ))}
            </div>
            <textarea
              rows={4}
              value={currentNotes}
              onChange={(e) => setNotesDraft(e.target.value)}
              placeholder="Recruiter notes"
            />
            <div className="detail-save-row">
              <button type="button" className="btn btn-primary" disabled={!changed} onClick={handleSave}>
                Save decision
              </button>
              {saveMessage && <span className="page-note">{saveMessage}</span>}
            </div>
          </section>
        </aside>
      </div>
    </div>
  );
}

export default function MatchDetail() {
  const { id } = useParams();
  // The key resets all drafts when you move to another candidate.
  return <MatchDetailView key={id} id={id} />;
}