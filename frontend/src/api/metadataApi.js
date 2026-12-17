import { apiClient } from './client';

export const metadataApi = {
  getCategories: async (departmentId = null) => {
    const params = departmentId ? { departmentId } : {};
    const res = await apiClient.get('/categories', { params });
    return res.data.data;
  },

  getCategoryById: async (id) => {
    const res = await apiClient.get(`/categories/${id}`);
    return res.data.data;
  },

  getDepartments: async () => {
    const res = await apiClient.get('/departments');
    return res.data.data;
  },

  getDepartmentById: async (id) => {
    const res = await apiClient.get(`/departments/${id}`);
    return res.data.data;
  },
};
