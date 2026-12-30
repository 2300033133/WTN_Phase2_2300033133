import api from './apiClient';

export const salaryStructureService = {
  getHistory: (employeeId) => api.get(`/salary-structures/employee/${employeeId}`),
  save: (payload) => api.post('/salary-structures', payload)
};
