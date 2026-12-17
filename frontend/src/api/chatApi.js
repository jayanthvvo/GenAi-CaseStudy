import { apiClient } from './client';

export const chatApi = {
  /**
   * Retrieves all persisted chat messages for a session from MySQL.
   * @param {string} sessionId
   * @returns {Promise<Array>} List of ChatMessageDto objects
   */
  getSessionMessages: async (sessionId) => {
    const res = await apiClient.get('/chat/messages', {
      params: { sessionId },
    });
    return res.data?.data || [];
  },

  /**
   * Retrieves all persisted chat messages for a user by email from MySQL.
   * @param {string} email
   * @returns {Promise<Array>} List of ChatMessageDto objects
   */
  getUserMessages: async (email) => {
    const res = await apiClient.get('/chat/user', {
      params: { email },
    });
    return res.data?.data || [];
  },

  /**
   * Permanently deletes all chat messages for a session from MySQL.
   * @param {string} sessionId
   * @returns {Promise<number>} Number of deleted messages
   */
  deleteSessionMessages: async (sessionId) => {
    const res = await apiClient.delete(`/chat/session/${encodeURIComponent(sessionId)}`);
    return res.data?.data ?? 0;
  },
};
