import { apiClient } from './client';

export const staffApi = {
  getAssignedIssues: async (params = {}) => {
    const res = await apiClient.get('/staff/assigned', { params });
    return res.data;
  },
  claimIssue: async (id) => {
    const res = await apiClient.post(`/staff/claim/${id}`);
    return res.data;
  },
};
