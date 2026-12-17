import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import apiClient from '../api/client';
import '../styles/DataPage.css';
import './BulkImport.css';

const STEPS = [
  { key: 'PARSING', label: 'Parsing' },
  { key: 'VECTORIZING', label: 'Vectorizing' },
  { key: 'AI_QUESTIONS', label: 'AI questions' },
  { key: 'DONE', label: 'Done' },
];

const STEP_INDEX = { QUEUED: -1, PARSING: 0, VECTORIZING: 1, AI_QUESTIONS: 2, DONE: 3 };
const MAX_TOTAL_BYTES = 60 * 1024 * 1024;

function formatSize(bytes) {
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function StageTicker({ stage }) {
  if (stage === 'FAILED') return <span className="status-tag status-rejected">Failed</span>;
  if (stage === 'SKIPPED') return <span className="status-tag status-applied">Skipped</span>;

  const current = STEP_INDEX[stage] ?? -1;
  return (
    <ol className="ticker" aria-label={`Progress: ${stage}`}>
      {STEPS.map((step, index) => {
        let state = 'pending';
        if (stage === 'DONE' || index < current) state = 'complete';
        else if (index === current) state = 'active';
        return (
          <li key={step.key} className={'ticker-step ' + state}>
            <span className="ticker-bar" />
            <span className="ticker-label">{step.label}</span>
          </li>
        );
      })}
    </ol>
  );
}

export default function BulkImport() {
  const [jobProfiles, setJobProfiles] = useState([]);
  const [jobProfileId, setJobProfileId] = useState('');
  const [files, setFiles] = useState([]);
  const [dragActive, setDragActive] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [uploadPercent, setUploadPercent] = useState(0);
  const [error, setError] = useState('');
  const [batchId, setBatchId] = useState(null);
  const [batch, setBatch] = useState(null);
  const [recent, setRecent] = useState([]);
  const [historyVersion, setHistoryVersion] = useState(0);
  const inputRef = useRef(null);

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get('/job-profiles');
        if (!ignore) setJobProfiles(response.data);
      } catch {
        if (!ignore) setError('Job profiles could not be loaded.');
      }
    }
    load();
    return () => { ignore = true; };
  }, []);

  useEffect(() => {
    let ignore = false;
    async function load() {
      try {
        const response = await apiClient.get('/imports');
        if (!ignore) setRecent(response.data);
      } catch {
        // The history is optional.
      }
    }
    load();
    return () => { ignore = true; };
  }, [historyVersion]);

  // Checks the import every 1.5 seconds until every file has finished.
  useEffect(() => {
    if (!batchId) return undefined;
    let ignore = false;
    let timer = null;

    async function poll() {
      try {
        const response = await apiClient.get(`/imports/${batchId}`);
        if (ignore) return;
        setBatch(response.data);
        if (response.data.finished) {
          setHistoryVersion((v) => v + 1);
        } else {
          timer = setTimeout(poll, 1500);
        }
      } catch {
        if (!ignore) setError('Progress could not be loaded. Check that the backend is running.');
      }
    }

    poll();
    return () => {
      ignore = true;
      clearTimeout(timer);
    };
  }, [batchId]);

  const addFiles = (list) => {
    const incoming = Array.from(list);
    setFiles((prev) => {
      const seen = new Set(prev.map((f) => `${f.name}:${f.size}`));
      return [...prev, ...incoming.filter((f) => !seen.has(`${f.name}:${f.size}`))];
    });
  };

  const removeFile = (index) => setFiles((prev) => prev.filter((_, i) => i !== index));

  const totalBytes = files.reduce((sum, f) => sum + f.size, 0);
  const tooBig = totalBytes > MAX_TOTAL_BYTES;

  const startImport = async () => {
    setError('');
    setUploading(true);
    setUploadPercent(0);

    const data = new FormData();
    data.append('jobProfileId', jobProfileId);
    files.forEach((file) => data.append('files', file));

    try {
      const response = await apiClient.post('/imports', data, {
        onUploadProgress: (event) => {
          if (event.total) setUploadPercent(Math.round((event.loaded * 100) / event.total));
        },
      });
      setFiles([]);
      setBatch(response.data);
      setBatchId(response.data.id);
    } catch (err) {
      setError(err.response?.data?.message ?? 'The import could not be started.');
    } finally {
      setUploading(false);
    }
  };

  const viewBatch = (id) => {
    setError('');
    setBatch(null);
    setBatchId(id);
  };

  const resetImport = () => {
    setBatch(null);
    setBatchId(null);
  };

  const processed = batch ? batch.imported + batch.skipped + batch.failed : 0;
  const percent = batch && batch.totalFiles > 0 ? Math.round((processed * 100) / batch.totalFiles) : 0;

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Bulk Import</h1>
          <p className="page-note">
            Drop a ZIP of PDF resumes, or several PDFs. Each resume is read, added as a candidate, and scored against the job profile you choose.
          </p>
        </div>
      </div>

      {error && <div className="form-error" role="alert">{error}</div>}

      {!batch && (
        <div className="form-panel">
          <div className="form-field">
            <label htmlFor="import-job">Evaluate against</label>
            <select
              id="import-job"
              className="import-select"
              value={jobProfileId}
              onChange={(e) => setJobProfileId(e.target.value)}
            >
              <option value="">Select a job profile</option>
              {jobProfiles.map((j) => <option key={j.id} value={j.id}>{j.title}</option>)}
            </select>
          </div>

          <div
            className={'dropzone' + (dragActive ? ' active' : '')}
            role="button"
            tabIndex={0}
            aria-label="Choose resume files"
            onClick={() => inputRef.current.click()}
            onKeyDown={(e) => {
              if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                inputRef.current.click();
              }
            }}
            onDragOver={(e) => {
              e.preventDefault();
              setDragActive(true);
            }}
            onDragLeave={() => setDragActive(false)}
            onDrop={(e) => {
              e.preventDefault();
              setDragActive(false);
              addFiles(e.dataTransfer.files);
            }}
          >
            <div className="dropzone-title">Drop resumes here</div>
            <div className="dropzone-note">A ZIP of PDFs, or several PDF files. Click to browse.</div>
            <input
              ref={inputRef}
              type="file"
              multiple
              accept=".zip,.pdf,application/pdf,application/zip"
              className="hidden-file-input"
              onChange={(e) => {
                addFiles(e.target.files);
                e.target.value = '';
              }}
            />
          </div>

          {files.length > 0 && (
            <>
              <ul className="file-list">
                {files.map((file, index) => (
                  <li key={`${file.name}:${file.size}`} className="file-row">
                    <span className="file-name">{file.name}</span>
                    <span className="file-size">{formatSize(file.size)}</span>
                    <button type="button" className="link-button" onClick={() => removeFile(index)}>Remove</button>
                  </li>
                ))}
              </ul>
              <p className="import-note">
                {files.length} file{files.length === 1 ? '' : 's'}, {formatSize(totalBytes)} in total.
                {tooBig && ' That is more than the 60 MB limit. Remove some files.'}
              </p>
            </>
          )}

          <div className="form-actions" style={{ marginTop: 16, alignItems: 'center' }}>
            <button
              type="button"
              className="btn btn-primary"
              disabled={!jobProfileId || files.length === 0 || uploading || tooBig}
              onClick={startImport}
            >
              {uploading ? `Uploading ${uploadPercent}%` : 'Start import'}
            </button>
            <span className="import-note">
              Parsing reads the PDF text. Vectorizing builds the TF-IDF vectors and skill match behind the score. AI questions writes the interview questions.
            </span>
          </div>
        </div>
      )}

      {batch && (
        <>
          <section className="import-panel">
            <div className="import-head">
              <div>
                <div className="import-label">Import {batch.id} for {batch.jobProfileTitle}</div>
                <h2>{batch.finished ? 'Import finished' : 'Import in progress'}</h2>
              </div>
              <div className="import-counts">
                <span><strong>{batch.imported}</strong> imported</span>
                <span><strong>{batch.skipped}</strong> skipped</span>
                <span><strong>{batch.failed}</strong> failed</span>
              </div>
            </div>
            <div className="overall-track" role="progressbar" aria-valuenow={percent} aria-valuemin={0} aria-valuemax={100}>
              <div className="overall-fill" style={{ width: `${percent}%` }} />
            </div>
            <div className="import-note">{processed} of {batch.totalFiles} files finished</div>
            {batch.finished && (
              <div className="form-actions" style={{ marginTop: 16 }}>
                <Link className="btn btn-primary" to="/pipeline">Open Pipeline</Link>
                <Link className="btn" to="/dashboard">Open Dashboard</Link>
                <button type="button" className="btn" onClick={resetImport}>Import more</button>
              </div>
            )}
          </section>

          <table className="data-table import-table">
            <thead>
              <tr><th>File</th><th>Candidate</th><th>Progress</th><th>Result</th></tr>
            </thead>
            <tbody>
              {batch.items.map((item) => (
                <tr key={item.id}>
                  <td className="file-name">{item.fileName}</td>
                  <td>{item.candidateName ?? ''}</td>
                  <td><StageTicker stage={item.stage} /></td>
                  <td className="cell-muted">
                    {item.message}
                    {item.evaluationId && (
                      <> <Link className="table-link" to={`/evaluations/${item.evaluationId}`}>Open</Link></>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      {recent.length > 0 && (
        <section className="import-panel" style={{ marginTop: 28 }}>
          <div className="import-label">Recent imports</div>
          <ul className="file-list" style={{ marginTop: 8 }}>
            {recent.map((r) => (
              <li key={r.id} className="file-row">
                <span className="file-name">Import {r.id}, {r.jobProfileTitle}</span>
                <span className="file-size">{r.imported} imported, {r.skipped} skipped, {r.failed} failed</span>
                <button type="button" className="link-button" onClick={() => viewBatch(r.id)}>View</button>
              </li>
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}