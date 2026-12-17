import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient from '../api/client';
import '../styles/DataPage.css';
import './Inbox.css';

function formatWhen(iso) {
  return new Date(iso).toLocaleString(undefined, {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export default function Inbox() {
  const [emails, setEmails] = useState(null);
  const [loadError, setLoadError] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [openId, setOpenId] = useState(null);

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get('/inbox');
        if (!ignore) setEmails(response.data);
      } catch {
        if (!ignore) setLoadError(true);
      }
    }
    load();
    return () => { ignore = true; };
  }, [reloadKey]);

  const simulate = async (mode) => {
    setMessage('');
    setBusy(true);
    try {
      await apiClient.post(`/inbox/simulate?mode=${mode}`);
      setReloadKey((k) => k + 1);
    } catch (err) {
      setMessage(err.response?.data?.message ?? 'The mock inbox could not deliver an email.');
    } finally {
      setBusy(false);
    }
  };

  if (loadError) {
    return <p className="empty-note">The inbox could not be loaded. Check that the backend is running.</p>;
  }

  const unmatched = emails ? emails.filter((m) => !m.matched && m.direction === 'INBOUND').length : 0;

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Inbox</h1>
          <p className="page-note">
            Emails from candidates are matched to them by the sender's address. This is a mock inbox for demonstration: nothing here is a real mailbox.
          </p>
        </div>
        <div className="form-actions">
          <button type="button" className="btn btn-primary" disabled={busy} onClick={() => simulate('next')}>
            Deliver next email
          </button>
          <button type="button" className="btn" disabled={busy} onClick={() => simulate('all')}>
            Deliver all 8
          </button>
        </div>
      </div>

      {message && <div className="form-error" role="alert">{message}</div>}

      {emails && emails.length > 0 && (
        <p className="filter-count">{emails.length} messages, {unmatched} from unrecognized senders</p>
      )}

      {emails && emails.length === 0 ? (
        <p className="empty-note">The inbox is empty. Use Deliver next email to receive the first message.</p>
      ) : (
        <ul className="mail-list">
          {(emails ?? []).map((mail) => (
            <li key={mail.id} className="mail-row">
              <button
                type="button"
                className="mail-summary"
                aria-expanded={openId === mail.id}
                onClick={() => setOpenId(openId === mail.id ? null : mail.id)}
              >
                <span className="mail-from">
                  {mail.direction === 'OUTBOUND' ? 'You' : (mail.candidateName ?? mail.fromAddress)}
                </span>
                <span className="mail-subject">{mail.subject}</span>
                <span className="mail-when">{formatWhen(mail.receivedAt)}</span>
              </button>

              <div className="mail-tags">
                {mail.direction === 'OUTBOUND' && <span className="status-tag status-applied">Sent (logged)</span>}
                {mail.direction === 'INBOUND' && mail.matched && <span className="status-tag status-interviewing">Matched</span>}
                {mail.direction === 'INBOUND' && !mail.matched && <span className="status-tag status-screening">Unmatched</span>}
                {mail.evaluationId && (
                  <Link className="table-link" to={`/evaluations/${mail.evaluationId}`}>Open candidate</Link>
                )}
                {mail.matched && !mail.evaluationId && <span className="mail-meta">Not evaluated yet</span>}
              </div>

              {openId === mail.id && (
                <div className="mail-body">
                  <div className="mail-meta">From {mail.fromAddress}, to {mail.toAddress}</div>
                  <p>{mail.body}</p>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}