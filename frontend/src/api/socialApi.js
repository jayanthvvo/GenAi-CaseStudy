import { apiClient } from './client';

export const socialApi = {
  toggleUpvote: async (issueId) => {
    const res = await apiClient.post(`/issues/${issueId}/upvote`);
    return res.data.data;
  },

  addComment: async (issueId, commentText, isInternalNote = false) => {
    const res = await apiClient.post(`/issues/${issueId}/comments`, {
      commentText,
      isInternalNote,
    });
    return res.data.data;
  },
};
