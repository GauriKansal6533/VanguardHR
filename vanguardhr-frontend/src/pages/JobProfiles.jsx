import { useEffect, useState } from 'react';
import apiClient from '../api/client';
import '../styles/DataPage.css';

const EMPTY_FORM = { id: null, title: '', description: '', requiredSkills: '' };

export default function JobProfiles() {
  const [jobProfiles, setJobProfiles] = useState([]);
  const [loaded, setLoaded] = useState(false);
  const [form, setForm] = useState(null);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let ignore = false;
    async function fetchJobProfiles() {
      const response = await apiClient.get('/job-profiles');
      if (!ignore) {
        setJobProfiles(response.data);
        setLoaded(true);
      }
    }
    fetchJobProfiles();
    return () => { ignore = true; };
  }, [reloadKey]);

  const handleChange = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const handleSave = async (e) => {
    e.preventDefault();
    setError('');
    try {
      if (form.id) {
        await apiClient.put(`/job-profiles/${form.id}`, form);
      } else {
        await apiClient.post('/job-profiles', form);
      }
      setForm(null);
      setReloadKey((k) => k + 1);
    } catch {
      setError('Could not save the job profile. Check the fields and try again.');
    }
  };

  const handleDelete = async (job) => {
    if (!window.confirm(`Delete ${job.title} and all evaluations against it?`)) return;
    await apiClient.delete(`/job-profiles/${job.id}`);
    setReloadKey((k) => k + 1);
  };

  return (
    <div>
      <div className="page-head">
        <div>
          <h1>Job Profiles</h1>
          <p className="page-note">Required skills drive the matched and missing skill display.</p>
        </div>
        <button className="btn btn-primary" onClick={() => { setError(''); setForm(EMPTY_FORM); }}>
          Add Job Profile
        </button>
      </div>

      {form && (
        <form className="form-panel" onSubmit={handleSave}>
          <h2>{form.id ? 'Edit Job Profile' : 'New Job Profile'}</h2>
          {error && <div className="form-error">{error}</div>}

          <div className="form-field">
            <label>Title</label>
            <input value={form.title ?? ''} onChange={handleChange('title')} required />
          </div>
          <div className="form-field">
            <label>Description</label>
            <textarea rows={4} value={form.description ?? ''} onChange={handleChange('description')} required />
          </div>
          <div className="form-field">
            <label>Required Skills</label>
            <input value={form.requiredSkills ?? ''} onChange={handleChange('requiredSkills')} required />
            <span className="form-hint">Comma separated, for example: Java, Spring Boot, SQL</span>
          </div>

          <div className="form-actions">
            <button type="submit" className="btn btn-primary">Save</button>
            <button type="button" className="btn" onClick={() => setForm(null)}>Cancel</button>
          </div>
        </form>
      )}

      {loaded && jobProfiles.length === 0 ? (
        <p className="empty-note">No job profiles yet.</p>
      ) : (
        <table className="data-table">
          <thead>
            <tr><th>Title</th><th>Required Skills</th><th></th></tr>
          </thead>
          <tbody>
            {jobProfiles.map((j) => (
              <tr key={j.id}>
                <td>{j.title}</td>
                <td className="cell-muted">{j.requiredSkills}</td>
                <td>
                  <div className="row-actions">
                    <button className="btn btn-small" onClick={() => { setError(''); setForm(j); }}>Edit</button>
                    <button className="btn btn-small btn-danger" onClick={() => handleDelete(j)}>Delete</button>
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