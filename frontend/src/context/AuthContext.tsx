import React, { createContext, useContext, useEffect, useState } from 'react';
import { apiFetch } from '../lib/api';
import { User } from '../types/match';

interface AuthContextValue {
  user: User | null;
  token: string | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<User>;
  signup: (name: string, email: string, password: string) => Promise<User>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [token, setToken] = useState<string | null>(() => localStorage.getItem('krikbuzz_token'));
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const stored = localStorage.getItem('krikbuzz_token');
    if (!stored) {
      setLoading(false);
      return;
    }

    apiFetch<{ user: User }>('/api/auth/me', { token: stored })
      .then((res) => {
        setUser(res.user);
        setToken(stored);
      })
      .catch(() => {
        localStorage.removeItem('krikbuzz_token');
        setUser(null);
        setToken(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const login = async (email: string, password: string): Promise<User> => {
    const res = await apiFetch<{ token: string; user: User }>('/api/auth/login', {
      method: 'POST',
      token: null,
      body: JSON.stringify({ email, password }),
    });
    localStorage.setItem('krikbuzz_token', res.token);
    setToken(res.token);
    setUser(res.user);
    return res.user;
  };

  const signup = async (name: string, email: string, password: string): Promise<User> => {
    const res = await apiFetch<{ token: string; user: User }>('/api/auth/signup', {
      method: 'POST',
      token: null,
      body: JSON.stringify({ name, email, password }),
    });
    localStorage.setItem('krikbuzz_token', res.token);
    setToken(res.token);
    setUser(res.user);
    return res.user;
  };

  const logout = () => {
    localStorage.removeItem('krikbuzz_token');
    setToken(null);
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ user, token, loading, login, signup, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
