import axios from 'axios';

/** Base URL of the Spring Boot backend. Change it in frontend/.env (VITE_API_BASE_URL) if needed. */
export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 180000, // AI analysis can take a while
});

/** Header that the backend requires for every DELETE request (safety rule). */
export const CONFIRM_DELETE = { headers: { 'X-Confirm-Action': 'DELETE' } };

/** Turns any Axios error into a readable sentence for the user. */
export function errorMessage(error) {
  if (!error) return 'Unknown error';
  if (error.code === 'ERR_NETWORK') {
    return `Cannot reach the backend at ${API_BASE_URL}. Is it running (mvn spring-boot:run)?`;
  }
  const data = error.response?.data;
  if (data?.message) {
    if (data.fieldErrors && Object.keys(data.fieldErrors).length) {
      const details = Object.entries(data.fieldErrors).map(([f, m]) => `${f}: ${m}`).join(', ');
      return `${data.message} (${details})`;
    }
    return data.message;
  }
  if (error.code === 'ECONNABORTED') return 'The request took too long and was cancelled.';
  return error.message || 'Unexpected error';
}

export default api;
