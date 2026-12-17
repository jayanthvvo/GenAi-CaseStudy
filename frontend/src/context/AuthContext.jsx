import React, { createContext, useContext, useState, useEffect } from 'react';
import { authApi } from '../api/authApi';

const AuthContext = createContext(null);

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(() => {
    try {
      const token = localStorage.getItem('accessToken');
      const saved = localStorage.getItem('user');
      if (token && saved) {
        return JSON.parse(saved);
      }
      if (!token && saved) {
        localStorage.removeItem('user');
      }
    } catch {
      localStorage.removeItem('user');
    }
    return null;
  });
  const [loading, setLoading] = useState(() => Boolean(localStorage.getItem('accessToken')));

  useEffect(() => {
    let cancelled = false;

    const initAuth = async () => {
      const token = localStorage.getItem('accessToken');
      if (token) {
        try {
          const profile = await authApi.getProfile({ timeout: 8000 });
          if (!cancelled) {
            setUser(profile);
            localStorage.setItem('user', JSON.stringify(profile));
          }
        } catch (err) {
          console.error('Failed to restore session:', err);
          if (!cancelled) {
            logout();
          }
        }
      } else if (!cancelled) {
        localStorage.removeItem('user');
        setUser(null);
      }
      if (!cancelled) {
        setLoading(false);
      }
    };

    const handleSessionExpired = () => {
      if (!cancelled) {
        setUser(null);
        setLoading(false);
      }
    };

    window.addEventListener('auth:session-expired', handleSessionExpired);
    initAuth();

    return () => {
      cancelled = true;
      window.removeEventListener('auth:session-expired', handleSessionExpired);
    };
  }, []);

  const login = async (usernameOrEmail, password) => {
    const data = await authApi.login(usernameOrEmail, password);
    localStorage.setItem('accessToken', data.accessToken);
    localStorage.setItem('refreshToken', data.refreshToken);
    localStorage.setItem('user', JSON.stringify(data.user));
    setUser(data.user);
    return data.user;
  };

  const register = async (fullName, email, password, phoneNumber, username) => {
    const data = await authApi.register(fullName, email, password, phoneNumber, username);
    return data;
  };

  const logout = () => {
    localStorage.removeItem('accessToken');
    localStorage.removeItem('refreshToken');
    localStorage.removeItem('user');
    localStorage.removeItem('civic_chat_session_guest');
    setUser(null);
  };

  const updateUserProfile = async (payload) => {
    const updated = await authApi.updateProfile(payload);
    setUser(updated);
    localStorage.setItem('user', JSON.stringify(updated));
    return updated;
  };

  const isResident = user?.role === 'ROLE_RESIDENT';
  const isStaff = user?.role === 'ROLE_STAFF';
  const isAdmin = user?.role === 'ROLE_ADMIN';
  const isAuthenticated = !!user;

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        isAuthenticated,
        isResident,
        isStaff,
        isAdmin,
        login,
        register,
        updateUserProfile,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};
