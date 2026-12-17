import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient from '../api/client';
import { useEventVersion } from '../notifications/NotificationContext';
import './ScorecardCard.css';

const NEXT_STEP = {
  ADVANCE: 'Move forward',
  HOLD: 'Needs another look',
  DO_NOT_ADVANCE: 'Not a fit for this role',
};

function Rating({ label, value }) {
  const safe = value ?? 0;
  return (
    <div className="rating">
      <div className="rating-label">{label}</div>
      <div className="rating-value">{value ?? '-'}<span>/5</span></div>
      <div className="bar-track"><div className="bar-fill" style={{ width: `${(safe / 5) * 100}%` }} /></div>
    </div>
  );
}

function Lines({ items }) {
  if (!items || items.length === 0) return <p className="score-note">None listed.</p>;
  return (
    <ul className="score-list">
      {items.map((item, index) => <li key={index}>{item}</li>)}
    </ul>
  );
}

// The latest AI written scorecard from a live interview, or the state it is in.
export default function ScorecardCard({ evaluationId }) {
  const eventVersion = useEventVersion();
  const [cards, setCards] = useState(null);

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get(`/evaluations/${evaluationId}/scorecards`);
        if (!ignore) setCards(response.data);
      } catch {
        if (!ignore) setCards([]);
      }
    }
    load();
    return () => { ignore = true; };
  }, [evaluationId, eventVersion]);

  if (cards === null) return <p className="score-note">Loading scorecard.</p>;

  if (cards.length === 0) {
    return (
      <p className="score-note">
        No interview scorecard yet. Run a live interview with the copilot to create one.{' '}
        <Link className="table-link" to={`/copilot?evaluation=${evaluationId}`}>Start one</Link>
      </p>
    );
  }

  const card = cards[0];

  if (card.status === 'PENDING') {
    return <p className="score-note">Writing the scorecard. A notification will appear when it is ready.</p>;
  }
  if (card.status === 'FAILED') {
    return <p className="score-note">The scorecard could not be written. The transcript is not kept, so it cannot be retried.</p>;
  }

  const minutes = Math.max(1, Math.round(card.durationSeconds / 60));

  return (
    <div>
      <div className="rating-row">
        <Rating label="Overall" value={card.overallRating} />
        <Rating label="Communication" value={card.communication} />
        <Rating label="Technical depth" value={card.technicalDepth} />
      </div>

      <p className="score-summary">{card.summary}</p>

      <div className="score-title">Strengths</div>
      <Lines items={card.strengths} />

      <div className="score-title">Points to verify</div>
      <Lines items={card.concerns} />

      <div className="score-title">Suggested next step</div>
      <p className="score-summary">{NEXT_STEP[card.recommendation] ?? 'Needs another look'}</p>

      <p className="score-note">
        An AI draft from {card.answerCount} candidate answers over about {minutes} minutes, saved by {card.createdBy}. The transcript is not kept. The recruiter makes the decision.
      </p>
    </div>
  );
}