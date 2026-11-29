import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import * as SecureStore from 'expo-secure-store';

import { api, setToken, setUnauthorizedHandler } from './api';

const TOKEN_KEY = 'vitconnect.token';
const AuthContext = createContext(null);

/**
 * Keeps the logged-in student and their JWT. The token is stored in the phone's secure storage
 * (Android Keystore), so the student stays logged in after closing the app.
 */
export function AuthProvider({ children }) {
  const [token, setTokenState] = useState(null);
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  const applyToken = useCallback(async (value) => {
    setToken(value);
    setTokenState(value);
    if (value) await SecureStore.setItemAsync(TOKEN_KEY, value);
    else await SecureStore.deleteItemAsync(TOKEN_KEY);
  }, []);

  const logout = useCallback(async () => {
    setUser(null);
    await applyToken(null);
  }, [applyToken]);

  useEffect(() => {
    setUnauthorizedHandler(() => logout());
    (async () => {
      try {
        const saved = await SecureStore.getItemAsync(TOKEN_KEY);
        if (saved) {
          setToken(saved);
          setUser(await api('/api/users/me'));
          setTokenState(saved);
        }
      } catch {
        await applyToken(null);
      } finally {
        setLoading(false);
      }
    })();
  }, [applyToken, logout]);

  const login = useCallback(async (email, password) => {
    const res = await api('/api/auth/login', { method: 'POST', body: { email, password } });
    setUser(res.user);
    await applyToken(res.token);
  }, [applyToken]);

  const register = useCallback(async (form) => {
    const res = await api('/api/auth/register', { method: 'POST', body: form });
    setUser(res.user);
    await applyToken(res.token);
  }, [applyToken]);

  const refreshMe = useCallback(async () => setUser(await api('/api/users/me')), []);

  const value = useMemo(
    () => ({ token, user, loading, login, register, logout, refreshMe, setUser }),
    [token, user, loading, login, register, logout, refreshMe],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
