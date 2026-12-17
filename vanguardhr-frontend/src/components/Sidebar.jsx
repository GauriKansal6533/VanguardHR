import { NavLink } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { useBlindMode } from '../blind/BlindModeContext';
import { useTheme } from '../theme/ThemeContext';
import './Sidebar.css';

const NAV_ITEMS = [
  { to: '/dashboard', label: 'Dashboard' },
  { to: '/pipeline', label: 'Pipeline' },
  { to: '/analytics', label: 'Analytics' },
  { to: '/candidates', label: 'Candidates' },
  { to: '/inbox', label: 'Inbox' },
  { to: '/import', label: 'Bulk Import' },
  { to: '/job-profiles', label: 'Job Profiles' },
  { to: '/interview-room', label: 'Interview Room' },
  { to: '/copilot', label: 'Live Copilot' },
];

export default function Sidebar() {
  const { fullName, organizationName, logout } = useAuth();
  const { theme, setTheme } = useTheme();
  const { blind, loaded, toggle } = useBlindMode();

  return (
    <aside className="sidebar">
      <div className="sidebar-brand">
        <h1>VanguardHR</h1>
        <span className="sidebar-brand-sub">Recruiter Workspace</span>
      </div>

      <nav className="sidebar-nav">
        {NAV_ITEMS.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            className={({ isActive }) => 'sidebar-link' + (isActive ? ' active' : '')}
          >
            {item.label}
          </NavLink>
        ))}
      </nav>

      <div className="sidebar-footer">
        <div className="blind-switch">
          <div className="blind-text">
            <span className="blind-title">Blind mode</span>
            <span className="blind-sub">{blind ? 'On, details are hidden' : 'Off'}</span>
          </div>
          <button
            type="button"
            className="switch"
            role="switch"
            aria-checked={blind}
            aria-label="Blind mode"
            disabled={!loaded}
            onClick={toggle}
          >
            <span className="switch-knob" />
          </button>
        </div>

        <div className="theme-switch" role="group" aria-label="Colour theme">
          <button type="button" aria-pressed={theme === 'light'} onClick={() => setTheme('light')}>
            Light
          </button>
          <button type="button" aria-pressed={theme === 'dark'} onClick={() => setTheme('dark')}>
            Dark
          </button>
        </div>
        <div className="sidebar-org">{organizationName}</div>
        <div className="sidebar-user">{fullName}</div>
        <button className="sidebar-logout" onClick={logout}>Sign Out</button>
      </div>
    </aside>
  );
}