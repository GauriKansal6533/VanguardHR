import './ScoreIndicator.css';

export default function ScoreIndicator({ score }) {
  const percent = Math.round(score * 100);
  return (
    <div className="score-indicator">
      <div className="score-number">{percent}</div>
      <div className="score-rule">
        <div className="score-rule-fill" style={{ width: `${percent}%` }} />
        <div className="score-marker" style={{ left: `${percent}%` }} />
      </div>
    </div>
  );
}