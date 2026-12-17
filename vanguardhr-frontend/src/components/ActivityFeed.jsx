import { useEffect, useState } from 'react';
import apiClient from '../api/client';
import { useEventVersion } from '../notifications/NotificationContext';
import './ActivityFeed.css';

function formatWhen(iso) {
  return new Date(iso).toLocaleString(undefined, {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function formatActor(actor) {
  return actor === 'system' ? 'System' : actor;
}

// With an evaluationId it shows that candidate's timeline. Without one it shows the organization's recent activity.
// Change "version" to make it reload.
export default function ActivityFeed({ evaluationId = null, limit = 12, version = 0, emptyText = 'No activity yet.' }) {
  const [entries, setEntries] = useState(null);
  const eventVersion = useEventVersion();

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const url = evaluationId ? `/evaluations/${evaluationId}/activity` : `/activity?limit=${limit}`;
        const response = await apiClient.get(url);
        if (!ignore) setEntries(response.data);
      } catch {
        if (!ignore) setEntries([]);
      }
    }
    load();
    return () => { ignore = true; };
  }, [evaluationId, limit, version, eventVersion]);

  if (entries === null) return <p className="activity-meta">Loading activity.</p>;
  if (entries.length === 0) return <p className="activity-meta">{emptyText}</p>;

  return (
    <ul className="activity-list">
      {entries.map((entry) => (
        <li key={entry.id} className="activity-item">
          {!evaluationId && <div className="activity-who">{entry.candidateName}</div>}
          <div>{entry.detail}</div>
          <div className="activity-meta">{formatActor(entry.actor)}, {formatWhen(entry.createdAt)}</div>
        </li>
      ))}
    </ul>
  );
}