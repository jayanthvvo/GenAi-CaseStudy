import { apiClient } from './client';

export const authApi = {
  login: async (usernameOrEmail, password) => {
    const res = await apiClient.post('/auth/login', {
      usernameOrEmail,
      email: usernameOrEmail,
      username: usernameOrEmail,
      password,
    });
    return res.data;
  },

  register: async (fullName, email, password, phoneNumber, username = null) => {
    const payload = typeof fullName === 'object'
      ? fullName
      : {
          fullName,
          email,
          password,
          phoneNumber,
          username: username || (email && email.includes('@') ? email.split('@')[0] : undefined),
        };
    const res = await apiClient.post('/auth/register', payload);
    return res.data;
  },

  getProfile: async (config = {}) => {
    const res = await apiClient.get('/auth/me', config);
    return res.data.data;
  },

  updateProfile: async (payload) => {
    const res = await apiClient.put('/auth/me', payload);
    return res.data.data;
  },

  verifyEmail: async (email, code) => {
    const res = await apiClient.post('/auth/verify-email', { email, code });
    return res.data;
  },

  resendVerification: async (email) => {
    const res = await apiClient.post('/auth/resend-verification', { email });
    return res.data;
  },

  forgotPassword: async (email) => {
    const res = await apiClient.post('/auth/forgot-password', { email });
    return res.data;
  },

  resetPassword: async (email, code, newPassword) => {
    const res = await apiClient.post('/auth/reset-password', { email, code, newPassword });
    return res.data;
  },
};
