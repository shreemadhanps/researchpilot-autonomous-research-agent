import api from './api';

/** Upload a PDF. onProgress receives 0-100. */
export const uploadPdf = (file, title, category, onProgress) => {
  const form = new FormData();
  form.append('file', file);
  if (title) form.append('title', title);
  if (category) form.append('category', category);
  return api
    .post('/analysis/upload', form, {
      onUploadProgress: (e) => {
        if (onProgress && e.total) onProgress(Math.round((e.loaded * 100) / e.total));
      },
    })
    .then((r) => r.data);
};

export const listAnalyses = () => api.get('/analysis').then((r) => r.data);
