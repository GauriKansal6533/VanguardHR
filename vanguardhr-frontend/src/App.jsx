import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { ThemeProvider } from './theme/ThemeContext';
import { AuthProvider } from './auth/AuthContext';
import { NotificationProvider } from './notifications/NotificationContext';
import { BlindModeProvider } from './blind/BlindModeContext';
import ProtectedRoute from './auth/ProtectedRoute';
import Login from './pages/Login';
import DashboardLayout from './layouts/DashboardLayout';
import Dashboard from './pages/Dashboard';
import Pipeline from './pages/Pipeline';
import Candidates from './pages/Candidates';
import BulkImport from './pages/BulkImport';
import JobProfiles from './pages/JobProfiles';
import InterviewRoom from './pages/InterviewRoom';
import MatchDetail from './pages/MatchDetail';
import Compare from './pages/Compare';
import Analytics from './pages/Analytics';
import Inbox from './pages/Inbox';
import Copilot from './pages/Copilot';

export default function App() {
  return (
    <ThemeProvider>
      <AuthProvider>
        <NotificationProvider>
          <BlindModeProvider>
            <BrowserRouter>
              <Routes>
                <Route path="/login" element={<Login />} />
                <Route path="/" element={<ProtectedRoute><DashboardLayout /></ProtectedRoute>}>
                  <Route path="dashboard" element={<Dashboard />} />
                  <Route path="pipeline" element={<Pipeline />} />
                  <Route path="candidates" element={<Candidates />} />
                  <Route path="import" element={<BulkImport />} />
                  <Route path="job-profiles" element={<JobProfiles />} />
                  <Route path="interview-room" element={<InterviewRoom />} />
                  <Route path="evaluations/:id" element={<MatchDetail />} />
                  <Route path="compare" element={<Compare />} />
                  <Route path="analytics" element={<Analytics />} />
                  <Route path="inbox" element={<Inbox />} />
                  <Route path="copilot" element={<Copilot />} />
                  <Route index element={<Navigate to="/dashboard" replace />} />
                </Route>
                <Route path="*" element={<Navigate to="/dashboard" replace />} />
              </Routes>
            </BrowserRouter>
          </BlindModeProvider>
        </NotificationProvider>
      </AuthProvider>
    </ThemeProvider>
  );
}