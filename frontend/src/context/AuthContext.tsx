import React, { createContext, useContext, useEffect, useState } from 'react';
import { api, getStoredToken, setStoredToken } from '../api/client';

interface AuthState {
  loading: boolean;
  ownerId: string | null;
  email: string | null;
  slug: string | null;
  setSession: (token: string, ownerId: string, email: string, slug: string) => void;
  logout: () => void;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [loading, setLoading] = useState(true);
  const [ownerId, setOwnerId] = useState<string | null>(null);
  const [email, setEmail] = useState<string | null>(null);
  const [slug, setSlug] = useState<string | null>(null);

  useEffect(() => {
    const token = getStoredToken();
    if (!token) {
      setLoading(false);
      return;
    }
    api
      .me()
      .then((me) => {
        setOwnerId(me.ownerId);
        setEmail(me.email);
        setSlug(me.slug);
      })
      .catch(() => {
        setStoredToken(null);
        setOwnerId(null);
        setEmail(null);
        setSlug(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const setSession = (token: string, nextOwnerId: string, nextEmail: string, nextSlug: string) => {
    setStoredToken(token);
    setOwnerId(nextOwnerId);
    setEmail(nextEmail);
    setSlug(nextSlug);
  };

  const logout = () => {
    setStoredToken(null);
    setOwnerId(null);
    setEmail(null);
    setSlug(null);
  };

  return (
    <AuthContext.Provider value={{ loading, ownerId, email, slug, setSession, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
