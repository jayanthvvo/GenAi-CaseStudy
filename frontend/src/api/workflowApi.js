import { apiClient } from './client';

export const workflowApi = {
  updateStatus: async (id, payload) => {
    const res = await apiClient.patch(`/issues/${id}/status`, payload);
    return res.data.data;
  },

  verifyResolution: async (id, action, reason, reopenImageKey) => {
    const res = await apiClient.post(`/issues/${id}/verify`, {
      action,
      reason,
      reopenImageKey,
    });
    return res.data.data;
  },

  assignStaff: async (id, departmentId, assignedStaffId, notes) => {
    const res = await apiClient.post(`/issues/${id}/assign`, {
      departmentId,
      assignedStaffId,
      notes,
    });
    return res.data.data;
  },
};
