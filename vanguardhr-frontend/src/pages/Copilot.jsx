import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import apiClient, { API_BASE_URL } from '../api/client';
import AudioWaveform from '../components/AudioWaveform';
import { useMicrophone } from '../hooks/useMicrophone';
import { useSpeechRecognition } from '../hooks/useSpeechRecognition';
import '../styles/DataPage.css';
import './Copilot.css';

const WS_BASE_URL = API_BASE_URL.replace(/\/api$/, '').replace(/^http/, 'ws');

let nextItemId = 1;

function formatTime(totalSeconds) {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`;
}

export default function Copilot() {
  const [searchParams] = useSearchParams();
  const [evaluations, setEvaluations] = useState([]);
  const [loadState, setLoadState] = useState('loading');
  const [selectedId, setSelectedId] = useState(searchParams.get('evaluation') ?? '');
  const [phase, setPhase] = useState('setup');
  const [connection, setConnection] = useState('idle');
  const [lines, setLines] = useState([]);
  const [speaker, setSpeaker] = useState('CANDIDATE');
  const [hints, setHints] = useState([]);
  const [tips, setTips] = useState([]);
  const [notice, setNotice] = useState('');
  const [hintsOn, setHintsOn] = useState(true);
  const [speaking, setSpeaking] = useState(false);
  const [elapsed, setElapsed] = useState(0);
  const [error, setError] = useState('');
  const [endMessage, setEndMessage] = useState('');
  const socketRef = useRef(null);
  const speakerRef = useRef('CANDIDATE');
  const hintsOnRef = useRef(true);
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

  // Close the connection if the page is left during an interview.
  useEffect(() => () => socketRef.current?.close(), []);

  const handleFinalText = useCallback((text) => {
    const line = { id: nextItemId++, speaker: speakerRef.current, text };
    setLines((prev) => [...prev, line]);
    const socket = socketRef.current;
    if (socket && socket.readyState === WebSocket.OPEN) {
      socket.send(`${line.speaker}\t${text.replace(/[\t\r\n]+/g, ' ')}`);
    }
  }, []);

  const speech = useSpeechRecognition({ lang: 'en-IN', onFinalText: handleFinalText });

  const handleServerMessage = useCallback((raw) => {
    let message;
    try {
      message = JSON.parse(raw);
    } catch {
      return;
    }
    if (message.type === 'hint') {
      const hintId = nextItemId++;
      const tipId = nextItemId++;
      if (message.suggestedQuestion) {
        setHints((prev) => [{ id: hintId, text: message.suggestedQuestion }, ...prev].slice(0, 6));
      }
      if (message.complianceTip) {
        setTips((prev) => [{ id: tipId, text: message.complianceTip, source: 'AI' }, ...prev].slice(0, 6));
      }
    } else if (message.type === 'compliance') {
      setTips((prev) => [{ id: nextItemId++, text: message.tip, source: 'Rule' }, ...prev].slice(0, 6));
    } else if (message.type === 'notice') {
      setNotice(message.message);
    }
  }, []);

  const evaluation = evaluations.find((e) => String(e.id) === selectedId);

  const chooseSpeaker = (value) => {
    speakerRef.current = value;
    setSpeaker(value);
  };

  const toggleHints = (enabled) => {
    hintsOnRef.current = enabled;
    setHintsOn(enabled);
    const socket = socketRef.current;
    if (socket && socket.readyState === WebSocket.OPEN) {
      socket.send(`CONTROL\t${enabled ? 'HINTS_ON' : 'HINTS_OFF'}`);
    }
  };

  const handleStart = async () => {
    setError('');
    setNotice('');
    if (!speech.supported) {
      setError('This browser cannot turn speech into text. Use Chrome or Edge on a computer.');
      return;
    }

    const micStarted = await mic.start();
    if (!micStarted) {
      setError('The microphone could not be started. Allow microphone access in the browser and try again.');
      return;
    }

    try {
      const response = await apiClient.post('/copilot/ticket', { evaluationId: Number(selectedId) });
      const socket = new WebSocket(`${WS_BASE_URL}/ws/copilot?ticket=${response.data.ticket}`);
      socketRef.current = socket;
      socket.onopen = () => {
        setConnection('open');
        socket.send(`CONTROL\t${hintsOnRef.current ? 'HINTS_ON' : 'HINTS_OFF'}`);
      };
      socket.onmessage = (event) => handleServerMessage(event.data);
      socket.onclose = () => setConnection('closed');
      socket.onerror = () => setConnection('closed');

      setLines([]);
      setHints([]);
      setTips([]);
      setElapsed(0);
      setSpeaking(false);
      setEndMessage('');
      setConnection('connecting');
      setPhase('live');
      speech.start();
    } catch (err) {
      mic.stop();
      setError(err.response?.data?.message ?? 'The interview could not be started. Check that the backend is running.');
    }
  };

  const handleEnd = async () => {
    speech.stop();
    mic.stop();
    socketRef.current?.close();
    setSpeaking(false);
    setPhase('ended');

    const candidateAnswers = lines.filter((l) => l.speaker === 'CANDIDATE').length;
    if (candidateAnswers === 0) {
      setEndMessage('The candidate was not heard, so no scorecard was written.');
      return;
    }

    try {
      await apiClient.post(`/evaluations/${selectedId}/scorecard`, {
        transcript: lines.map((l) => ({ speaker: l.speaker, text: l.text })),
        durationSeconds: elapsed,
      });
      setEndMessage('The scorecard is being written. A notification will appear when it is ready, and it will show on the candidate page.');
    } catch (err) {
      setEndMessage(err.response?.data?.message ?? 'The scorecard could not be started. The transcript is not saved anywhere.');
    }
  };

  if (phase === 'setup') {
    return (
      <div>
        <div className="page-head">
          <div>
            <h1>Live Copilot</h1>
            <p className="page-note">
              Speak naturally. Finished sentences are sent to the server, which suggests follow-up questions, flags unfair questions, and writes a scorecard at the end.
            </p>
          </div>
        </div>

        <div className="form-panel">
          <h2>Choose a candidate</h2>
          {loadState === 'error' && <div className="form-error">The candidate list could not be loaded.</div>}
          {error && <div className="form-error" role="alert">{error}</div>}
          {!speech.supported && (
            <div className="form-error">This browser cannot turn speech into text. Use Chrome or Edge on a computer.</div>
          )}

          <select className="cp-select" value={selectedId} onChange={(e) => setSelectedId(e.target.value)} aria-label="Candidate to interview">
            <option value="">Select an evaluation</option>
            {evaluations.map((e) => (
              <option key={e.id} value={e.id}>{e.candidateName}, {e.jobProfileTitle}</option>
            ))}
          </select>

          <div className="form-actions" style={{ marginTop: 16, alignItems: 'center' }}>
            <button
              type="button"
              className="btn btn-primary"
              disabled={!evaluation || !speech.supported}
              onClick={handleStart}
            >
              Start interview
            </button>
          </div>

          <p className="cp-privacy">
            Chrome and Edge send your audio to their own speech service to turn it into text. This app's server receives only the text. Short pieces of the conversation text are also sent to the AI model (Gemini) to write hints and the scorecard, and on the free tier Google may use them to improve its products. Use invented data, or candidates who have agreed. The transcript is not stored. Only the scorecard is.
          </p>
        </div>
      </div>
    );
  }

  if (phase === 'ended') {
    return (
      <div>
        <div className="page-head">
          <div>
            <h1>Interview ended</h1>
            <p className="page-note">{lines.length} sentences captured over {formatTime(elapsed)}.</p>
          </div>
        </div>
        <div className="form-panel">
          <p className="cp-note-text">{endMessage}</p>
          <div className="form-actions" style={{ marginTop: 16 }}>
            <Link className="btn btn-primary" to={`/evaluations/${selectedId}`}>Open candidate</Link>
            <button type="button" className="btn" onClick={() => { setSelectedId(''); setPhase('setup'); setConnection('idle'); }}>
              Start another
            </button>
          </div>
        </div>
      </div>
    );
  }

  const questionBank = evaluation?.generatedQuestions ?? [];
  const latestHint = hints[0];
  const earlierHints = hints.slice(1);

  return (
    <div>
      <div className="cp-topbar">
        <div>
          <h1>Live Copilot</h1>
          <span className="cp-badge">{connection === 'open' ? 'Connected' : connection === 'connecting' ? 'Connecting' : 'Connection lost'}</span>
        </div>
        <button type="button" className="btn btn-danger" onClick={handleEnd}>End interview</button>
      </div>

      {connection === 'closed' && (
        <div className="form-error" role="alert">
          The connection to the server was lost. Hints are paused, but the transcript is still being kept, and ending the interview will still write the scorecard.
        </div>
      )}
      {notice && <div className="cp-notice" role="status">{notice}</div>}
      {speech.error && speech.error !== 'unsupported' && (
        <div className="form-error" role="alert">Speech recognition reported: {speech.error}. Check the microphone and your internet connection.</div>
      )}

      <div className="cp-grid">
        <div className="cp-column">
          <section className={'cp-card' + (speaking ? ' speaking' : '')}>
            <div className="cp-eyebrow">Candidate</div>
            <h2 className="cp-name">{evaluation?.candidateName}</h2>
            <div className="cp-role">{evaluation?.jobProfileTitle}</div>

            <AudioWaveform analyser={mic.analyser} active={mic.status === 'live'} onActivityChange={setSpeaking} />

            <div className="cp-status-row">
              <span className="cp-state">{speaking ? 'Speaking' : speech.listening ? 'Listening' : 'Starting'}</span>
              <span className="cp-timer">{formatTime(elapsed)}</span>
            </div>

            <div className="cp-speaker" role="group" aria-label="Who is speaking">
              <button type="button" aria-pressed={speaker === 'INTERVIEWER'} onClick={() => chooseSpeaker('INTERVIEWER')}>
                Interviewer is speaking
              </button>
              <button type="button" aria-pressed={speaker === 'CANDIDATE'} onClick={() => chooseSpeaker('CANDIDATE')}>
                Candidate is speaking
              </button>
            </div>
            <p className="cp-note-text">The microphone cannot tell voices apart, so choose who is speaking.</p>
          </section>

          <section className="cp-card">
            <div className="cp-eyebrow">Transcript</div>
            {lines.length === 0 && !speech.interim && (
              <p className="cp-note-text">Start speaking. Finished sentences appear here after a short pause.</p>
            )}
            <ul className="cp-transcript">
              {lines.map((line) => (
                <li key={line.id}>
                  <span className={'cp-who ' + (line.speaker === 'INTERVIEWER' ? 'cp-who-int' : 'cp-who-cand')}>
                    {line.speaker === 'INTERVIEWER' ? 'Interviewer' : 'Candidate'}
                  </span>
                  {line.text}
                </li>
              ))}
              {speech.interim && <li className="cp-interim">{speech.interim}</li>}
            </ul>
          </section>
        </div>

        <div className="cp-column">
          <section className="cp-card">
            <div className="cp-card-head">
              <div className="cp-eyebrow">Suggested question</div>
              <label className="cp-toggle">
                <input type="checkbox" checked={hintsOn} onChange={(e) => toggleHints(e.target.checked)} />
                AI hints
              </label>
            </div>
            {!latestHint && (
              <p className="cp-note-text">
                {hintsOn
                  ? 'A suggestion appears after about a minute of conversation, and then at most every 20 seconds.'
                  : 'AI hints are off. The question bank below still works.'}
              </p>
            )}
            {latestHint && <p key={latestHint.id} className="cp-hint cp-enter">{latestHint.text}</p>}
            {earlierHints.length > 0 && (
              <>
                <div className="cp-subtitle">Earlier suggestions</div>
                <ul className="cp-earlier">
                  {earlierHints.map((hint) => <li key={hint.id}>{hint.text}</li>)}
                </ul>
              </>
            )}
          </section>

          <section className="cp-card">
            <div className="cp-eyebrow">Fairness check</div>
            {tips.length === 0 ? (
              <p className="cp-note-text">Nothing to flag. If a question drifts toward age, family, religion, origin, health or politics, a tip appears here at once.</p>
            ) : (
              <ul className="cp-tips">
                {tips.map((tip) => (
                  <li key={tip.id} className="cp-tip cp-enter">
                    <span className="cp-source">{tip.source}</span>
                    {tip.text}
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="cp-card">
            <div className="cp-eyebrow">Question bank</div>
            {questionBank.length === 0 ? (
              <p className="cp-note-text">No prepared questions for this evaluation.</p>
            ) : (
              <ol className="cp-bank">
                {questionBank.map((question, index) => <li key={index}>{question}</li>)}
              </ol>
            )}
          </section>
        </div>
      </div>
    </div>
  );
}