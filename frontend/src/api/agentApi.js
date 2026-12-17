import axios from 'axios';

const AGENT_BASE_URL = import.meta.env.VITE_AGENT_BASE_URL || 'http://localhost:8000/api/v1/agent';
const API_BASE_URL = '/api/v1';
const AGENT_TIMEOUT_MS = 90000;

const agentClient = axios.create({
  baseURL: AGENT_BASE_URL,
  timeout: AGENT_TIMEOUT_MS,
  headers: {
    'Content-Type': 'application/json',
  },
});

agentClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken');
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

agentClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    if (error.response?.status === 401 && !originalRequest?._retry) {
      const refreshToken = localStorage.getItem('refreshToken');
      if (!refreshToken) {
        return Promise.reject(error);
      }
      originalRequest._retry = true;
      try {
        const { data } = await axios.post(`${API_BASE_URL}/auth/refresh-token`, { refreshToken });
        localStorage.setItem('accessToken', data.accessToken);
        localStorage.setItem('refreshToken', data.refreshToken);
        originalRequest.headers.Authorization = `Bearer ${data.accessToken}`;
        if (typeof originalRequest.data === 'string') {
          try {
            const parsed = JSON.parse(originalRequest.data);
            if ('auth_token' in parsed) {
              parsed.auth_token = data.accessToken;
              originalRequest.data = JSON.stringify(parsed);
            }
          } catch {}
        }
        return agentClient(originalRequest);
      } catch (refreshError) {
        return Promise.reject(refreshError);
      }
    }
    return Promise.reject(error);
  }
);

export const agentApi = {
  chat: async (payload) => {
    const res = await agentClient.post('/chat', payload);
    return res.data;
  },

  residentChat: async (payload) => {
    const res = await agentClient.post('/resident/chat', { ...payload, persona: 'RESIDENT' });
    return res.data;
  },

  staffChat: async (payload) => {
    const res = await agentClient.post('/staff/chat', { ...payload, persona: 'STAFF' });
    return res.data;
  },

  adminChat: async (payload) => {
    const res = await agentClient.post('/admin/chat', { ...payload, persona: 'ADMIN' });
    return res.data;
  },

  upvoteCandidate: async (sessionId, issueId, authToken) => {
    const res = await agentClient.post('/upvote', {
      session_id: sessionId,
      issue_id: issueId,
      auth_token: authToken,
    });
    return res.data;
  },

  clearSession: async (sessionId) => {
    try {
      const res = await agentClient.delete(`/session/${encodeURIComponent(sessionId)}`, {
        timeout: 5000,
      });
      return res.data;
    } catch (e) {
      console.debug('Failed to clear agent in-memory session:', e);
      return null;
    }
  },
};
