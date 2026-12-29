import axios from 'axios';

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

const apiClient = axios.create({
  baseURL: API_BASE_URL,
});

apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem('vanguardhr_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const isAuthRequest = error.config?.url?.includes('/auth/');
    if ((status === 401 || status === 403) && !isAuthRequest) {
      localStorage.removeItem('vanguardhr_token');
      localStorage.removeItem('vanguardhr_name');
      localStorage.removeItem('vanguardhr_org');
      window.location.href = '/login';
    }
    return Promise.reject(error);
  }
);

export default apiClient;