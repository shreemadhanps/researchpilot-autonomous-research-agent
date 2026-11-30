import api, { CONFIRM_DELETE } from './api';

export const listReports = () => api.get('/reports').then((r) => r.data);
export const getReport = (id) => api.get(`/reports/${id}`).then((r) => r.data);
export const generateReport = (days = 7) => api.post('/reports/generate', null, { params: { days } }).then((r) => r.data);
export const deleteReport = (id) => api.delete(`/reports/${id}`, CONFIRM_DELETE);

/** Downloads the PDF as a file in the browser. */
export const downloadReportPdf = async (id, title) => {
  const res = await api.get(`/reports/${id}/pdf`, { responseType: 'blob' });
  const url = URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }));
  const a = document.createElement('a');
  a.href = url;
  a.download = `${(title || 'research-report').replace(/[^a-z0-9-_ ]/gi, '').trim() || 'report'}.pdf`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
};
