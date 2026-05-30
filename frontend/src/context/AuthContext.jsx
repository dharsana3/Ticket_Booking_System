import { createContext, useContext, useState, useCallback, useMemo } from 'react';
import { authApi } from '../api/endpoints.js';

const AuthContext = createContext(null);

function readStoredUser() {
  try {
    const raw = localStorage.getItem('auth.user');
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readStoredUser);

  const persist = (token, userData) => {
    localStorage.setItem('auth.token', token);
    localStorage.setItem('auth.user', JSON.stringify(userData));
    setUser(userData);
  };

  const login = useCallback(async (usernameOrEmail, password) => {
    const { data } = await authApi.login({ usernameOrEmail, password });
    persist(data.token, {
      id: data.userId,
      username: data.username,
      email: data.email,
      roles: data.roles,
    });
    return data;
  }, []);

  const register = useCallback(async (payload) => {
    const { data } = await authApi.register(payload);
    persist(data.token, {
      id: data.userId,
      username: data.username,
      email: data.email,
      roles: data.roles,
    });
    return data;
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem('auth.token');
    localStorage.removeItem('auth.user');
    setUser(null);
  }, []);

  const value = useMemo(() => ({
    user,
    isAuthenticated: !!user,
    isAdmin: !!user?.roles?.includes('ADMIN'),
    login,
    register,
    logout,
  }), [user, login, register, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
