import { apiClient } from './client';

export const issueApi = {
  createIssue: async (issueData) => {
    const res = await apiClient.post('/issues', issueData);
    return res.data.data;
  },

  getIssueById: async (id) => {
    const res = await apiClient.get(`/issues/${id}`);
    return res.data.data;
  },

  searchIssues: async (params = {}) => {
    const res = await apiClient.get('/issues', { params });
    return res.data;
  },

  checkNearbyDuplicates: async (latitude, longitude, categoryId, radiusMeters = 100) => {
    const res = await apiClient.get('/issues/nearby', {
      params: { latitude, longitude, categoryId, radiusMeters },
    });
    return res.data.data;
  },

  getMyReports: async (params = {}) => {
    const res = await apiClient.get('/issues/my-reports', { params });
    return res.data;
  },
};
