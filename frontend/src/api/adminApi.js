import { apiClient } from './client';

export const adminApi = {
  getDashboardAnalytics: async (timeRange = null) => {
    const params = timeRange && timeRange !== 'all' ? { timeRange } : {};
    const res = await apiClient.get('/admin/analytics/dashboard', { params });
    return res.data.data;
  },

  getDepartments: async () => {
    const res = await apiClient.get('/departments');
    return res.data.data;
  },

  createDepartment: async (deptData) => {
    const res = await apiClient.post('/admin/departments', deptData);
    return res.data.data;
  },

  getCategories: async () => {
    const res = await apiClient.get('/categories');
    return res.data.data;
  },

  createCategory: async (categoryData) => {
    const res = await apiClient.post('/admin/categories', categoryData);
    return res.data.data;
  },

  getUsers: async (role = null) => {
    const params = role ? { role } : {};
    const res = await apiClient.get('/admin/users', { params });
    return res.data.data;
  },

  updateUserRole: async (userId, role, departmentId = null) => {
    const params = { role };
    if (departmentId) params.departmentId = departmentId;
    const res = await apiClient.put(`/admin/users/${userId}/role`, null, { params });
    return res.data.data;
  },

  createStaff: async (staffData) => {
    const res = await apiClient.post('/admin/users/staff', staffData);
    return res.data.data;
  },

  deleteIssue: async (issueId, reason = '') => {
    const params = reason && reason.trim() ? { reason: reason.trim() } : {};
    const res = await apiClient.delete(`/admin/issues/${issueId}`, { params });
    return res.data.data;
  },
};
