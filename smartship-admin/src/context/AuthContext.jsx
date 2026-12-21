import { createContext, useContext, useEffect, useState, useCallback } from 'react';
import api, { AUTH_EXPIRED_EVENT } from '../services/api';
import {
  clearSession,
  getAccessToken,
  getAuthUser,
  getRefreshToken,
  setSession,
} from '../services/authStorage';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const token = getAccessToken();
    const storedUser = getAuthUser();
    if (token && storedUser && String(storedUser.role || '').toUpperCase() === 'ADMIN') {
      return storedUser;
    }
    return null;
  });

  useEffect(() => {
    const handleExpired = () => {
      setUser(null);
    };
    window.addEventListener(AUTH_EXPIRED_EVENT, handleExpired);
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, handleExpired);
  }, []);

  const login = useCallback(async (phoneNumber, password) => {
    const { data } = await api.post('/auth/login', {
      phoneNumber: phoneNumber.trim(),
      password,
    });

    const normalizedRole = String(data.role || '').toUpperCase();
    if (normalizedRole !== 'ADMIN') {
      // Revoke the non-admin token immediately so it does not remain active
      if (data.token) {
        try {
          await api.post(
            '/auth/logout',
            data.refreshToken ? { refreshToken: data.refreshToken } : {},
            { headers: { Authorization: `Bearer ${data.token}` } },
          );
        } catch {
          // Best-effort revoke
        }
      }
      clearSession();
      throw new Error('Tài khoản này không có quyền Quản trị viên (ADMIN).');
    }

    const userObj = {
      id: data.id,
      fullName: data.fullName || 'Administrator',
      phoneNumber: data.phoneNumber || phoneNumber.trim(),
      role: normalizedRole,
    };

    setSession({
      token: data.token,
      refreshToken: data.refreshToken,
      user: userObj,
    });
    setUser(userObj);
    return userObj;
  }, []);

  const logout = useCallback(async () => {
    const refreshToken = getRefreshToken();
    try {
      if (getAccessToken()) {
        await api.post('/auth/logout', refreshToken ? { refreshToken } : {});
      }
    } catch {
      // Always clear local session even if server revoke fails
    } finally {
      clearSession();
      setUser(null);
    }
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: Boolean(user && getAccessToken()),
        login,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
