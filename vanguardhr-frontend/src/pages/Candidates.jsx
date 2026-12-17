import { useEffect, useRef, useState } from 'react';
import apiClient from '../api/client';
import { useBlindMode } from '../blind/BlindModeContext';
import '../styles/DataPage.css';

const EMPTY_FORM = { id: null, name: '', email: '', resumeText: '' };
const EMAIL_PATTERN = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/;
function matchesSearch(candidate, search) {
  const needle = search.trim().toLowerCase();
  if (!needle) return true;
  return [candidate.name, candidate.email, candidate.resumeText]
    .some((value) => (value ?? '').toLowerCase().includes(needle));
}

export default function Candidates() {
  const [candidates, setCandidates] = useState([]);
  const [loaded, setLoaded] = useState(false);
  const [form, setForm] = useState(null);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  const [uploading, setUploading] = useState(false);
  const [uploadStatus, setUploadStatus] = useState('');
  const [search, setSearch] = useState('');
  const visibleCandidates = candidates.filter((c) => matchesSearch(c, search));
  const fileInputRef = useRef(null);
  const { blind } = useBlindMode();

  useEffect(() => {
    let ignore = false;
    async function fetchCandidates() {
      const response = await apiClient.get('/candidates');
      if (!ignore) {
        setCandidates(response.data);
        setLoaded(true);
      }
    }
    fetchCandidates();
    return () => { ignore = true; };
  }, [reloadKey]);

  const openForm = (candidate) => {
    setError('');
    setUploadStatus('');
    setForm(candidate);
  };

  const handleChange = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const handleFileChosen = async (e) => {
    const file = e.target.files[0];
    e.target.value = '';
    if (!file) return;

    setError('');
    setUploadStatus('');
    setUploading(true);
    try {
      const data = new FormData();
      data.append('file', file);
      const response = await apiClient.post('/candidates/extract-text', data);
      const text = response.data.text;
      const emailMatch = text.match(EMAIL_PATTERN);
      setForm((prev) => ({
        ...prev,
        resumeText: text,
        email: prev.email || (emailMatch ? emailMatch[0] : ''),
      }));
      setUploadStatus(`Text extracted from ${file.name}. Review it before saving.`);
    } catch (err) {
      if (err.response?.status === 413) {
        setUploadStatus('That file is too large. The limit is 5 MB.');
      } else {
        setUploadStatus(err.response?.data?.error ?? 'The file could not be processed.');
      }
    } finally {
      setUploading(false);
    }
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setError('');
    try {
      if (form.id) {
        await apiClient.put(`/candidates/${form.id}`, form);
      } else {
        await apiClient.post('/candidates', form);
      }
      setForm(null);
      setReloadKey((k) => k + 1);
    } catch {
      setError('Could not save the candidate. Check the fields and try again.');
    }
  };

  const handleDelete = async (candidate) => {
    if (!window.confirm(`Delete ${candidate.name} and all of their evaluations?`)) return;
    await apiClient.delete(`/candidates/${candidate.id}`);
    setReloadKey((k) => k + 1);
  };

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Candidates</h1>
          <p className="page-note">
  {blind
    ? 'Blind mode is on. Names and contact details are hidden, and candidates cannot be added, edited or deleted until it is turned off.'
    : 'The matching engine reads the resume text.'}
</p>
        </div>
        <button className="btn btn-primary" disabled={blind} onClick={() => openForm(EMPTY_FORM)}>
          Add Candidate
        </button>
      </div>

      {form && (
        <form className="form-panel" onSubmit={handleSave}>
          <h2>{form.id ? 'Edit Candidate' : 'New Candidate'}</h2>
          {error && <div className="form-error">{error}</div>}

          <div className="form-field">
            <label>Name</label>
            <input value={form.name ?? ''} onChange={handleChange('name')} required />
          </div>
          <div className="form-field">
            <label>Email</label>
            <input type="email" value={form.email ?? ''} onChange={handleChange('email')} required />
          </div>
          <div className="form-field">
            <label>Resume Text</label>
            <div className="upload-row">
              <input
                ref={fileInputRef}
                type="file"
                accept="application/pdf,.pdf"
                className="hidden-file-input"
                onChange={handleFileChosen}
              />
              <button
                type="button"
                className="btn btn-small"
                disabled={uploading}
                onClick={() => fileInputRef.current.click()}
              >
                {uploading ? 'Reading PDF' : 'Upload PDF'}
              </button>
              {uploadStatus && <span className="upload-status">{uploadStatus}</span>}
            </div>
            <textarea rows={8} value={form.resumeText ?? ''} onChange={handleChange('resumeText')} required />
            <span className="form-hint">Upload a text based PDF to fill this in, or paste the resume. You can edit the text before saving.</span>
          </div>

          <div className="form-actions">
            <button type="submit" className="btn btn-primary">Save</button>
            <button type="button" className="btn" onClick={() => setForm(null)}>Cancel</button>
          </div>
        </form>
      )}

      {candidates.length > 0 && (
        <div className="filter-bar">
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by name, email or resume text"
            aria-label="Search candidates"
          />
          <span className="filter-count">Showing {visibleCandidates.length} of {candidates.length}</span>
        </div>
      )}

      {candidates.length > 0 && visibleCandidates.length === 0 && (
        <p className="empty-note">No candidates match this search.</p>
      )}

      {loaded && candidates.length === 0 ? (
        <p className="empty-note">No candidates yet.</p>
      ) : (
        <table className="data-table">
          <thead>
            <tr><th>Name</th><th>Email</th><th>Resume</th><th>Actions</th></tr>
          </thead>
          <tbody>
            {visibleCandidates.map((c) => (
              <tr key={c.id}>
                <td>{c.name}</td>
                <td className="cell-muted">{c.email}</td>
                <td className="cell-muted">
                  {c.resumeText ? c.resumeText.slice(0, 90) + (c.resumeText.length > 90 ? '...' : '') : ''}
                </td>
                <td>
                  <div className="row-actions">
                    <button className="btn btn-small" disabled={blind} onClick={() => openForm(c)}>Edit</button>
                    <button className="btn btn-small btn-danger" disabled={blind} onClick={() => handleDelete(c)}>Delete</button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}