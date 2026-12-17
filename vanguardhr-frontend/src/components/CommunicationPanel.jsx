import { useEffect, useState } from 'react';
import apiClient from '../api/client';
import './CommunicationPanel.css';

function formatWhen(iso) {
  return new Date(iso).toLocaleString(undefined, {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });
}

// The email history with one candidate, shown as a conversation, plus a box to write a reply.
export default function CommunicationPanel({ candidateId }) {
  const [emails, setEmails] = useState(null);
  const [reloadKey, setReloadKey] = useState(0);
  const [subject, setSubject] = useState('');
  const [body, setBody] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get(`/candidates/${candidateId}/emails`);
        if (!ignore) setEmails(response.data);
      } catch {
        if (!ignore) setEmails([]);
      }
    }
    load();
    return () => { ignore = true; };
  }, [candidateId, reloadKey]);

  const send = async () => {
    setError('');
    setBusy(true);
    try {
      await apiClient.post(`/candidates/${candidateId}/emails`, { subject, body });
      setSubject('');
      setBody('');
      setReloadKey((k) => k + 1);
    } catch (err) {
      setError(err.response?.data?.message ?? 'The email could not be logged. Try again.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      {emails === null && <p className="comm-note">Loading messages.</p>}
      {emails && emails.length === 0 && (
        <p className="comm-note">No emails with this candidate yet. Messages from their address appear here automatically.</p>
      )}

      {emails && emails.length > 0 && (
        <ul className="comm-thread">
          {emails.map((mail) => (
            <li key={mail.id} className={'comm-bubble ' + (mail.direction === 'INBOUND' ? 'comm-in' : 'comm-out')}>
              <div className="comm-subject">{mail.subject}</div>
              <div className="comm-text">{mail.body}</div>
              <div className="comm-meta">
                {mail.direction === 'INBOUND' ? 'Received' : 'Logged'}, {formatWhen(mail.receivedAt)}
              </div>
            </li>
          ))}
        </ul>
      )}

      <div className="comm-compose">
        <input
          value={subject}
          onChange={(e) => setSubject(e.target.value)}
          placeholder="Subject"
          aria-label="Email subject"
        />
        <textarea
          rows={3}
          value={body}
          onChange={(e) => setBody(e.target.value)}
          placeholder="Write a message to the candidate"
          aria-label="Email message"
        />
        <button type="button" className="btn btn-small btn-primary" disabled={busy || !subject || !body} onClick={send}>
          {busy ? 'Saving' : 'Log email'}
        </button>
        <p className="comm-note">This only records the email in the history. Nothing is actually sent.</p>
        {error && <p className="comm-note comm-error">{error}</p>}
      </div>
    </div>
  );
}