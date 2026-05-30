import axios from 'axios';

const apiClient = axios.create({
  baseURL: '/api',
  headers: { 'Content-Type': 'application/json' },
});

// Attach JWT from localStorage on every request
apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem('auth.token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

// Centralised error shaping
apiClient.interceptors.response.use(
  (resp) => resp,
  (error) => {
    if (error.response?.status === 401) {
      // expired/invalid token — clear local state
      localStorage.removeItem('auth.token');
      localStorage.removeItem('auth.user');
    }
    return Promise.reject(error);
  }
);

export default apiClient;

export function extractErrorMessage(error) {
  const r = error?.response?.data;
  if (r?.message) return r.message;
  if (r?.fieldErrors?.length) {
    return r.fieldErrors.map((f) => `${f.field}: ${f.message}`).join('\n');
  }
  return error?.message || 'Something went wrong';
}
