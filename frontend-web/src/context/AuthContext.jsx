import React, { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { authApi, REFRESH_KEY, TOKEN_KEY } from '../api/apiClient';

const AuthContext = createContext(null);
const USER_KEY = 'gestopago_user';

// Sesión de 5 minutos (300 s) de inactividad con aviso visual 60 s antes
const INACTIVITY_LIMIT_SECONDS = 300;
const WARNING_THRESHOLD_SECONDS = 60;

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_KEY));
  const [user, setUser] = useState(() => {
    try {
      const saved = localStorage.getItem(USER_KEY);
      return saved ? JSON.parse(saved) : null;
    } catch {
      return null;
    }
  });
  const [loading, setLoading] = useState(Boolean(localStorage.getItem(TOKEN_KEY)));
  const [secondsLeft, setSecondsLeft] = useState(INACTIVITY_LIMIT_SECONDS);
  const lastActivityRef = useRef(Date.now());

  const guardarSesion = useCallback((authResp) => {
    if (authResp.accessToken) {
      localStorage.setItem(TOKEN_KEY, authResp.accessToken);
      setToken(authResp.accessToken);
    }
    if (authResp.refreshToken) {
      localStorage.setItem(REFRESH_KEY, authResp.refreshToken);
    }
    if (authResp.usuario) {
      localStorage.setItem(USER_KEY, JSON.stringify(authResp.usuario));
      setUser(authResp.usuario);
    }
    lastActivityRef.current = Date.now();
    setSecondsLeft(INACTIVITY_LIMIT_SECONDS);
  }, []);

  const limpiarSesion = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(REFRESH_KEY);
    localStorage.removeItem(USER_KEY);
    setToken(null);
    setUser(null);
  }, []);

  const logout = useCallback(async () => {
    try {
      if (localStorage.getItem(TOKEN_KEY)) {
        await authApi.logout();
      }
    } catch {
      // Ignorar si ya expiró
    } finally {
      limpiarSesion();
    }
  }, [limpiarSesion]);

  const refrescarPerfil = useCallback(async () => {
    if (!localStorage.getItem(TOKEN_KEY)) {
      setLoading(false);
      return null;
    }
    try {
      const perfil = await authApi.me();
      localStorage.setItem(USER_KEY, JSON.stringify(perfil));
      setUser(perfil);
      return perfil;
    } catch {
      limpiarSesion();
      return null;
    } finally {
      setLoading(false);
    }
  }, [limpiarSesion]);

  const extenderSesionActiva = useCallback(async () => {
    lastActivityRef.current = Date.now();
    setSecondsLeft(INACTIVITY_LIMIT_SECONDS);
    const refreshToken = localStorage.getItem(REFRESH_KEY);
    if (refreshToken) {
      try {
        const resp = await authApi.refresh(refreshToken);
        guardarSesion(resp);
      } catch {
        limpiarSesion();
      }
    }
  }, [guardarSesion, limpiarSesion]);

  useEffect(() => {
    refrescarPerfil();
  }, [refrescarPerfil]);

  useEffect(() => {
    const onExpired = () => limpiarSesion();
    const onRefreshed = () => {
      setToken(localStorage.getItem(TOKEN_KEY));
      lastActivityRef.current = Date.now();
      setSecondsLeft(INACTIVITY_LIMIT_SECONDS);
    };
    window.addEventListener('gestopago:session-expired', onExpired);
    window.addEventListener('gestopago:session-refreshed', onRefreshed);
    return () => {
      window.removeEventListener('gestopago:session-expired', onExpired);
      window.removeEventListener('gestopago:session-refreshed', onRefreshed);
    };
  }, [limpiarSesion]);

  // Monitor de inactividad de 5 minutos con aviso a los 60 segundos restantes
  useEffect(() => {
    if (!token) return undefined;

    const resetActivity = () => {
      const elapsed = Math.floor((Date.now() - lastActivityRef.current) / 1000);
      // Si no está aún en ventana de advertencia, reinicia automáticamente al detectar actividad
      if (INACTIVITY_LIMIT_SECONDS - elapsed > WARNING_THRESHOLD_SECONDS) {
        lastActivityRef.current = Date.now();
      }
    };

    const events = ['mousemove', 'keydown', 'click', 'scroll', 'touchstart'];
    events.forEach((ev) => window.addEventListener(ev, resetActivity, { passive: true }));

    const interval = setInterval(() => {
      const elapsed = Math.floor((Date.now() - lastActivityRef.current) / 1000);
      const remaining = Math.max(0, INACTIVITY_LIMIT_SECONDS - elapsed);
      setSecondsLeft(remaining);
      if (remaining === 0) {
        logout();
      }
    }, 1000);

    return () => {
      events.forEach((ev) => window.removeEventListener(ev, resetActivity));
      clearInterval(interval);
    };
  }, [token, logout]);

  const loginStep1 = async (identificador, password) => {
    return authApi.login({ identificador, password });
  };

  const registerStep1 = async (payload) => {
    return authApi.register(payload);
  };

  const verify2Fa = async (challengeToken, totpCode) => {
    const resp = await authApi.verify2Fa({ challengeToken, totpCode });
    guardarSesion(resp);
    return resp;
  };

  return (
    <AuthContext.Provider
      value={{
        token,
        user,
        loading,
        isAuthenticated: Boolean(token && user),
        secondsLeft,
        showInactivityWarning: Boolean(token && user && secondsLeft <= WARNING_THRESHOLD_SECONDS && secondsLeft > 0),
        loginStep1,
        registerStep1,
        verify2Fa,
        logout,
        refrescarPerfil,
        extenderSesionActiva
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth debe usarse dentro de AuthProvider');
  return ctx;
}
