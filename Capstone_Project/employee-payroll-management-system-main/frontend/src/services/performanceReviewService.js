import api from './apiClient';

export const performanceReviewService = {
  getMine: () => api.get('/performance-reviews/my'),
  getAll: () => api.get('/performance-reviews?page=0&size=100'),
  create: (payload) => api.post('/performance-reviews', payload)
};
