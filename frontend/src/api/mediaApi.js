import { apiClient } from './client';

export const mediaApi = {
  uploadFile: async (file) => {
    const formData = new FormData();
    formData.append('file', file);

    const res = await apiClient.post('/media/upload', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return res.data.data; // returns { fileKey, fileUrl, fileType, fileSize }
  },
};
