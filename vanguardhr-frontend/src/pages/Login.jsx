import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import './Login.css';

const RANKING = [
  { score: 92, y: 24 },
  { score: 81, y: 68 },
  { score: 74, y: 112 },
  { score: 58, y: 156 },
  { score: 41, y: 200 },
  { score: 27, y: 244 },
];

function BrandVisual() {
  const trackStart = 64;
  const trackLength = 340;
  return (
    <svg className="auth-visual" viewBox="0 0 420 268" role="img" aria-label="Candidates ranked by match score">
      {RANKING.map((row) => {
        const end = trackStart + (trackLength * row.score) / 100;
        return (
          <g key={row.y}>
            <text x="0" y={row.y + 8} className="auth-visual-score">{row.score}</text>
            <line x1={trackStart} y1={row.y} x2={trackStart + trackLength} y2={row.y} className="auth-visual-track" />
            <line x1={trackStart} y1={row.y} x2={end} y2={row.y} className="auth-visual-fill" />
            <circle cx={end} cy={row.y} r="5" className="auth-visual-marker" />
          </g>
        );
      })}
    </svg>
  );
}

function Field({ id, label, type = 'text', value, onChange, error, autoComplete }) {
  return (
    <div className="field-wrap">
      <div className="field">
        <input
          id={id}
          type={type}
          value={value}
          onChange={onChange}
          placeholder=" "
          autoComplete={autoComplete}
          aria-invalid={Boolean(error)}
        />
        <label htmlFor={id}>{label}</label>
      </div>
      {error && <span className="field-error">{error}</span>}
    </div>
  );
}

const EMPTY_FORM = { username: '', password: '', organizationName: '', fullName: '', email: '' };

export default function Login() {
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState(EMPTY_FORM);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);
  const { login, signup } = useAuth();
  const navigate = useNavigate();

  const update = (field) => (e) => setForm((prev) => ({ ...prev, [field]: e.target.value }));

  const switchMode = (next) => {
    setMode(next);
    setError('');
    setFieldErrors({});
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setFieldErrors({});
    setBusy(true);
    try {
      if (mode === 'login') {
        await login(form.username, form.password);
      } else {
        await signup({
          organizationName: form.organizationName,
          fullName: form.fullName,
          email: form.email,
          password: form.password,
        });
      }
      navigate('/dashboard');
    } catch (err) {
      if (!err.response) {
        setError('Cannot reach the server. Check that the backend is running.');
      } else {
        const fields = err.response.data?.fieldErrors ?? {};
        setFieldErrors(fields);
        if (Object.keys(fields).length === 0) {
          setError(err.response.data?.message ?? 'Something went wrong. Please try again.');
        }
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <aside className="auth-brand">
        <div>
          <div className="auth-brand-name">VanguardHR</div>
          <p className="auth-brand-line">Hire on evidence, not on keywords.</p>
        </div>

        <BrandVisual />

        <ul className="auth-brand-points">
          <li>Explainable match scores for every candidate</li>
          <li>Interview questions drawn from each skill gap</li>
          <li>A separate, isolated workspace for every organization</li>
        </ul>
      </aside>

      <main className="auth-form-side">
        <form className="auth-card" onSubmit={handleSubmit} noValidate>
          <div className="auth-tabs" role="tablist">
            <button type="button" role="tab" className="auth-tab" aria-selected={mode === 'login'} onClick={() => switchMode('login')}>
              Sign in
            </button>
            <button type="button" role="tab" className="auth-tab" aria-selected={mode === 'signup'} onClick={() => switchMode('signup')}>
              Create account
            </button>
          </div>

          <h1>{mode === 'login' ? 'Welcome back' : 'Create your workspace'}</h1>
          <p className="auth-sub">
            {mode === 'login'
              ? 'Sign in to your organization workspace.'
              : 'Your organization gets its own private candidates, jobs, and evaluations.'}
          </p>

          {error && <div className="auth-error">{error}</div>}

          {mode === 'login' ? (
            <>
              <Field id="username" label="Username or email" value={form.username} onChange={update('username')} error={fieldErrors.username} autoComplete="username" />
              <Field id="password" label="Password" type="password" value={form.password} onChange={update('password')} error={fieldErrors.password} autoComplete="current-password" />
            </>
          ) : (
            <>
              <Field id="organizationName" label="Organization name" value={form.organizationName} onChange={update('organizationName')} error={fieldErrors.organizationName} autoComplete="organization" />
              <Field id="fullName" label="Full name" value={form.fullName} onChange={update('fullName')} error={fieldErrors.fullName} autoComplete="name" />
              <Field id="email" label="Work email" type="email" value={form.email} onChange={update('email')} error={fieldErrors.email} autoComplete="email" />
              <Field id="password" label="Password, 8 characters or more" type="password" value={form.password} onChange={update('password')} error={fieldErrors.password} autoComplete="new-password" />
            </>
          )}

          <button type="submit" className="auth-submit" disabled={busy}>
            {busy ? 'Please wait' : mode === 'login' ? 'Sign in' : 'Create workspace'}
          </button>

          {mode === 'login' && (
            <p className="auth-demo">
              Demo accounts: admin / admin123 (Vanguard Demo Corp) and helix / helix123 (Helix Staffing, a separate organization).
            </p>
          )}
        </form>
      </main>
    </div>
  );
}