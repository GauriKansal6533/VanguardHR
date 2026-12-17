import { Outlet } from 'react-router-dom';
import Sidebar from '../components/Sidebar';
import Toasts from '../components/Toasts';
import './DashboardLayout.css';

export default function DashboardLayout() {
  return (
    <div className="app-shell">
      <Sidebar />
      <main className="app-content">
        <Outlet />
      </main>
      <Toasts />
    </div>
  );
}