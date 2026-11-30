import api, { CONFIRM_DELETE } from './api';

export const listTasks = (status = 'all', type = '') =>
  api.get('/tasks', { params: { status, type: type || undefined } }).then((r) => r.data);
export const upcomingTasks = (days = 7) => api.get('/tasks/upcoming', { params: { days } }).then((r) => r.data);
export const getReminders = () => api.get('/tasks/reminders').then((r) => r.data);
export const createTask = (task) => api.post('/tasks', task).then((r) => r.data);
export const updateTask = (id, task) => api.put(`/tasks/${id}`, task).then((r) => r.data);
export const toggleTask = (id) => api.patch(`/tasks/${id}/toggle`).then((r) => r.data);
export const deleteTask = (id) => api.delete(`/tasks/${id}`, CONFIRM_DELETE);
