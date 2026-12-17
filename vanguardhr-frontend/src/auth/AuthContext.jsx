import { createContext, useContext, useState } from 'react';
import apiClient from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(localStorage.getItem('vanguardhr_token'));
  const [fullName, setFullName] = useState(localStorage.getItem('vanguardhr_name'));
  const [organizationName, setOrganizationName] = useState(localStorage.getItem('vanguardhr_org'));

  const saveSession = (data) => {
    localStorage.setItem('vanguardhr_token', data.token);
    localStorage.setItem('vanguardhr_name', data.fullName);
    localStorage.setItem('vanguardhr_org', data.organizationName);
    setToken(data.token);
    setFullName(data.fullName);
    setOrganizationName(data.organizationName);
  };

  const login = async (username, password) => {
    const response = await apiClient.post('/auth/login', { username, password });
    saveSession(response.data);
  };

  const signup = async (details) => {
    const response = await apiClient.post('/auth/signup', details);
    saveSession(response.data);
  };

  const logout = () => {
    localStorage.removeItem('vanguardhr_token');
    localStorage.removeItem('vanguardhr_name');
    localStorage.removeItem('vanguardhr_org');
    setToken(null);
    setFullName(null);
    setOrganizationName(null);
  };

  return (
    <AuthContext.Provider
      value={{ token, fullName, organizationName, login, signup, logout, isAuthenticated: !!token }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}