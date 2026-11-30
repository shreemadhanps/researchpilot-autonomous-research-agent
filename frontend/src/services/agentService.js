import api, { API_BASE_URL, CONFIRM_DELETE } from './api';

export const getAgentStatus = () => api.get('/agent/status').then((r) => r.data);
export const startAgent = (payload) => api.post('/agent/start', payload).then((r) => r.data);
export const stopAgent = () => api.post('/agent/stop').then((r) => r.data);
export const killAgent = (reason) => api.post('/agent/kill', { reason }).then((r) => r.data);
export const resetKillSwitch = () => api.post('/agent/kill/reset').then((r) => r.data);
export const listExecutions = () => api.get('/agent/executions').then((r) => r.data);
export const getExecutionLogs = (id) => api.get(`/agent/executions/${id}/logs`).then((r) => r.data);
export const getToolHistory = (limit = 60) => api.get('/agent/logs/recent', { params: { limit } }).then((r) => r.data);
export const getProblems = (limit = 40) => api.get('/agent/logs/problems', { params: { limit } }).then((r) => r.data);
export const getTools = () => api.get('/agent/tools').then((r) => r.data);
export const traceUrl = (id) => `${API_BASE_URL}/agent/executions/${id}/trace`;

// topics + schedules
export const listTopics = () => api.get('/topics').then((r) => r.data);
export const createTopic = (t) => api.post('/topics', t).then((r) => r.data);
export const updateTopic = (id, t) => api.put(`/topics/${id}`, t).then((r) => r.data);
export const deleteTopic = (id) => api.delete(`/topics/${id}`, CONFIRM_DELETE);
