import './SkillChip.css';
export default function SkillChip({ label, matched }) {
  return (
    <span className={'skill-chip' + (matched ? ' matched' : ' missing')}>{label}</span>
  );
}