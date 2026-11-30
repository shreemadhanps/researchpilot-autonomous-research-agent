import api, { CONFIRM_DELETE } from './api';

export const searchArxiv = (query, max = 10, sortBy = 'relevance') =>
  api.get('/papers/search', { params: { query, max, sortBy } }).then((r) => r.data);

export const listPapers = (filters = {}) => {
  const params = {};
  Object.entries(filters).forEach(([k, v]) => {
    if (v !== '' && v !== null && v !== undefined) params[k] = v;
  });
  return api.get('/papers', { params }).then((r) => r.data);
};

export const getPaper = (id) => api.get(`/papers/${id}`).then((r) => r.data);
export const getPaperCategories = () => api.get('/papers/categories').then((r) => r.data);
export const savePaper = (paper) => api.post('/papers', paper).then((r) => r.data);
export const updatePaperCategory = (id, category) =>
  api.put(`/papers/${id}/category`, { category }).then((r) => r.data);
export const analysePaper = (id) => api.post(`/papers/${id}/analyse`).then((r) => r.data);
export const deletePaper = (id) => api.delete(`/papers/${id}`, CONFIRM_DELETE);
