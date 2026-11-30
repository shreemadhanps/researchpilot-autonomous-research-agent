import api, { CONFIRM_DELETE } from './api';

export const listNotes = (search, category) =>
  api.get('/notes', { params: { search: search || undefined, category: category || undefined } }).then((r) => r.data);
export const getNoteCategories = () => api.get('/notes/categories').then((r) => r.data);
export const createNote = (note) => api.post('/notes', note).then((r) => r.data);
export const updateNote = (id, note) => api.put(`/notes/${id}`, note).then((r) => r.data);
export const deleteNote = (id) => api.delete(`/notes/${id}`, CONFIRM_DELETE);
