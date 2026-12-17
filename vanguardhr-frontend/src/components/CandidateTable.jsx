import { Link } from 'react-router-dom';
import ScoreIndicator from './ScoreIndicator';
import { stageLabel } from '../constants/stages';
import './CandidateTable.css';

export default function CandidateTable({ evaluations, onSelect, selectedId, compareIds = [], onToggleCompare }) {
  return (
    <table className="candidate-table">
      <thead>
        <tr>
          {onToggleCompare && <th className="select-cell"><span className="visually-hidden">Select to compare</span></th>}
          <th>Candidate</th>
          <th>Job Profile</th>
          <th>Match</th>
          <th>Stage</th>
        </tr>
      </thead>
      <tbody>
        {evaluations.map((ev) => (
          <tr
            key={ev.id}
            className={ev.id === selectedId ? 'selected' : ''}
            onClick={() => onSelect(ev)}
          >
            {onToggleCompare && (
              <td className="select-cell" onClick={(event) => event.stopPropagation()}>
                <input
                  type="checkbox"
                  checked={compareIds.includes(ev.id)}
                  onChange={() => onToggleCompare(ev.id)}
                  aria-label={`Select ${ev.candidateName} to compare`}
                />
              </td>
            )}
            <td>
              <Link
                className="table-link"
                to={`/evaluations/${ev.id}`}
                onClick={(event) => event.stopPropagation()}
              >
                {ev.candidateName}
              </Link>
            </td>
            <td>{ev.jobProfileTitle}</td>
            <td><ScoreIndicator score={ev.matchScore} /></td>
            <td><span className={'status-tag status-' + ev.status.toLowerCase()}>{stageLabel(ev.status)}</span></td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}