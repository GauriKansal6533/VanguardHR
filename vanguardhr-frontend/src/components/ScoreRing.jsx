export default function ScoreRing({ value }) {
  const clamped = Math.min(Math.max(value ?? 0, 0), 1);
  const percent = Math.round(clamped * 100);
  const radius = 54;
  const circumference = 2 * Math.PI * radius;

  return (
    <svg className="score-ring" viewBox="0 0 140 140" role="img" aria-label={`Match score ${percent} percent`}>
      <circle className="score-ring-track" cx="70" cy="70" r={radius} />
      <circle
        className="score-ring-fill"
        cx="70"
        cy="70"
        r={radius}
        strokeDasharray={`${circumference * clamped} ${circumference}`}
        transform="rotate(-90 70 70)"
      />
      <text x="70" y="79" textAnchor="middle" className="score-ring-text">{percent}%</text>
    </svg>
  );
}