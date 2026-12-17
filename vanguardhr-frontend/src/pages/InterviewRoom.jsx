import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient from '../api/client';
import AudioWaveform from '../components/AudioWaveform';
import SkillChip from '../components/SkillChip';
import { useMicrophone } from '../hooks/useMicrophone';
import '../styles/DataPage.css';
import './InterviewRoom.css';

const REMINDERS = [
  'Ask every candidate for the same role the same core questions.',
  'Do not ask about age, marital status, religion, caste, health or family plans.',
  'Judge each answer against the skills the role requires.',
  'Write down what was said, not how the person sounded.',
];

const MIC_MESSAGES = {
  denied: 'Microphone access was blocked. Allow it in the browser address bar, then try again.',
  missing: 'No microphone was found on this computer.',
  unsupported: 'This browser does not support microphone access. Use a current version of Chrome or Edge.',
  error: 'The microphone could not be started. Close other apps that use it and try again.',
};

function candidateLabel(evaluation) {
  return `Candidate #${String(evaluation.id).padStart(3, '0')}`;
}

function formatTime(totalSeconds) {
  const pad = (n) => String(n).padStart(2, '0');
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  return hours > 0 ? `${pad(hours)}:${pad(minutes)}:${pad(seconds)}` : `${pad(minutes)}:${pad(seconds)}`;
}

export default function InterviewRoom() {
  const [evaluations, setEvaluations] = useState([]);
  const [loadState, setLoadState] = useState('loading');
  const [selectedId, setSelectedId] = useState('');
  const [phase, setPhase] = useState('setup');
  const [questionIndex, setQuestionIndex] = useState(0);
  const [notes, setNotes] = useState('');
  const [notesMessage, setNotesMessage] = useState('');
  const [isMuted, setIsMuted] = useState(false);
  const [speaking, setSpeaking] = useState(false);
  const [elapsed, setElapsed] = useState(0);
  const mic = useMicrophone();

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get('/evaluations');
        if (!ignore) {
          setEvaluations(response.data);
          setLoadState('ready');
        }
      } catch {
        if (!ignore) setLoadState('error');
      }
    }
    load();
    return () => { ignore = true; };
  }, []);

  useEffect(() => {
    if (phase !== 'live') return undefined;
    const timer = setInterval(() => setElapsed((seconds) => seconds + 1), 1000);
    return () => clearInterval(timer);
  }, [phase]);

  const evaluation = evaluations.find((e) => String(e.id) === selectedId);
  const micMessage = MIC_MESSAGES[mic.status];

  const handleStart = async () => {
    setNotesMessage('');
    const started = await mic.start();
    if (!started) return;
    setQuestionIndex(0);
    setNotes(evaluation.recruiterNotes ?? '');
    setIsMuted(false);
    setSpeaking(false);
    setElapsed(0);
    setPhase('live');
  };

  const handleToggleMute = () => {
    const next = !isMuted;
    mic.setMuted(next);
    setIsMuted(next);
    if (next) setSpeaking(false);
  };

  const saveNotes = async () => {
    try {
      await apiClient.put(`/evaluations/${evaluation.id}`, { recruiterNotes: notes });
      setEvaluations((prev) =>
        prev.map((e) => (e.id === evaluation.id ? { ...e, recruiterNotes: notes } : e))
      );
      setNotesMessage('Notes saved.');
    } catch {
      setNotesMessage('Notes could not be saved. Try again.');
    }
  };

  const handleEnd = async () => {
    mic.stop();
    setSpeaking(false);
    await saveNotes();
    setPhase('ended');
  };

  if (phase === 'setup') {
    return (
      <div>
        <div className="page-head">
          <div>
            <h1>Interview Room</h1>
            <p className="page-note">
              Audio only. The candidate appears by number, with no name or photo, so the conversation stays on skills.
            </p>
          </div>
        </div>

        <div className="form-panel">
          <h2>Choose a candidate</h2>
          {loadState === 'error' && <div className="form-error">The candidate list could not be loaded.</div>}
          {micMessage && <div className="form-error">{micMessage}</div>}

          {loadState === 'ready' && evaluations.length === 0 ? (
            <p className="room-muted">
              There are no evaluations yet. Run one from the Dashboard first. This room uses the interview questions generated there.
            </p>
          ) : (
            <>
              <select
                className="room-select"
                value={selectedId}
                onChange={(e) => setSelectedId(e.target.value)}
              >
                <option value="">Select an evaluation</option>
                {evaluations.map((e) => (
                  <option key={e.id} value={e.id}>
                    {candidateLabel(e)}, {e.jobProfileTitle}
                  </option>
                ))}
              </select>
              <div className="room-actions">
                <button
                  className="btn btn-primary"
                  disabled={!evaluation || mic.status === 'requesting'}
                  onClick={handleStart}
                >
                  {mic.status === 'requesting' ? 'Waiting for microphone' : 'Start Interview'}
                </button>
                <span className="room-muted">Your browser will ask for permission to use the microphone.</span>
              </div>
            </>
          )}
        </div>
      </div>
    );
  }

  if (phase === 'ended') {
    return (
      <div>
        <div className="page-head">
          <div>
            <h1>Interview Complete</h1>
            <p className="page-note">The candidate's identity is shown only now, after the interview.</p>
          </div>
        </div>

        <div className="form-panel">
          <div className="room-label">Candidate</div>
          <h2 className="room-reveal">{evaluation.candidateName}</h2>
          <p className="room-muted">
            {evaluation.jobProfileTitle}. Interviewed as {candidateLabel(evaluation)}. Duration {formatTime(elapsed)}.
          </p>
          {notesMessage && <p className="room-muted" style={{ marginTop: 12 }}>{notesMessage}</p>}
          <div className="room-actions">
            <Link className="btn btn-primary" to="/dashboard">Back to Dashboard</Link>
            <button
              className="btn"
              onClick={() => {
                setSelectedId('');
                setNotesMessage('');
                setPhase('setup');
              }}
            >
              Interview another candidate
            </button>
          </div>
        </div>
      </div>
    );
  }

  const questions = evaluation.generatedQuestions ?? [];
  const stateLabel = isMuted ? 'Muted' : speaking ? 'Speaking' : 'Listening';

  return (
    <div>
      <div className="room-topbar">
        <div>
          <h1>Live Interview</h1>
          <span className="room-badge">Blind mode</span>
        </div>
        <button className="btn btn-danger" onClick={handleEnd}>End Interview</button>
      </div>

      <div className="room-grid">
        <section className={'room-card' + (speaking ? ' speaking' : '')}>
          <div className="room-card-head">
            <div className="room-monogram">{String(evaluation.id).padStart(3, '0')}</div>
            <div>
              <div className="room-eyebrow">Blind candidate</div>
              <h2>{candidateLabel(evaluation)}</h2>
              <div className="room-role">{evaluation.jobProfileTitle}</div>
            </div>
          </div>

          <AudioWaveform
            analyser={mic.analyser}
            active={mic.status === 'live' && !isMuted}
            onActivityChange={setSpeaking}
          />

          <div className="room-status-row">
            <span className="room-state">{stateLabel}</span>
            <span className="room-timer">{formatTime(elapsed)}</span>
          </div>

          <div className="room-controls">
            <button className="btn" onClick={handleToggleMute}>{isMuted ? 'Unmute' : 'Mute'}</button>
          </div>

          <p className="room-privacy">
            The waveform is drawn in this browser from the microphone on this computer. Audio is not recorded and nothing is sent to the server.
          </p>
        </section>

        <div>
          <section className="room-panel">
            <div className="room-label">
              Suggested question{questions.length > 0 ? `, ${questionIndex + 1} of ${questions.length}` : ''}
            </div>
            {questions.length > 0 ? (
              <p className="room-question">{questions[questionIndex]}</p>
            ) : (
              <p className="room-muted">
  {evaluation.questionsStatus === 'PENDING'
    ? 'Questions are still being written.'
    : 'No questions are available for this evaluation.'}
</p>
            )}
            <div className="form-actions">
              <button
                className="btn btn-small"
                disabled={questionIndex === 0}
                onClick={() => setQuestionIndex((i) => i - 1)}
              >
                Previous
              </button>
              <button
                className="btn btn-small"
                disabled={questionIndex >= questions.length - 1}
                onClick={() => setQuestionIndex((i) => i + 1)}
              >
                Next
              </button>
            </div>
          </section>

          <section className="room-panel">
            {evaluation.missingSkills.length > 0 && (
              <>
                <div className="room-label">Missing skills, worth probing</div>
                <div style={{ marginBottom: 12 }}>
                  {evaluation.missingSkills.map((s) => <SkillChip key={s} label={s} matched={false} />)}
                </div>
              </>
            )}
            <div className="room-label">Matched skills, check the depth</div>
            <div>
              {evaluation.matchedSkills.map((s) => <SkillChip key={s} label={s} matched />)}
            </div>
          </section>

          <section className="room-panel">
            <div className="room-label">Fair interviewing reminders</div>
            <ul className="room-reminders">
              {REMINDERS.map((reminder) => <li key={reminder}>{reminder}</li>)}
            </ul>
          </section>

          <section className="room-panel room-notes">
            <div className="room-label">Interview notes</div>
            <textarea rows={5} value={notes} onChange={(e) => setNotes(e.target.value)} />
            <div className="room-save-row">
              <button className="btn btn-small" onClick={saveNotes}>Save notes</button>
              {notesMessage && <span className="room-muted">{notesMessage}</span>}
            </div>
          </section>
        </div>
      </div>
    </div>
  );
}