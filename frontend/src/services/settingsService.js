import api from './api';

export const getSettings = () => api.get('/settings').then((r) => r.data);
export const saveSettings = (s) => api.put('/settings', s).then((r) => r.data);
export const getDashboard = () => api.get('/dashboard').then((r) => r.data);
