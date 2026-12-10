import axios, { AxiosError } from 'axios';
import { authStorage } from './authStorage';
import type { ApiErrorResponse } from './commonTypes';

const baseURL = (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? '';

export const http = axios.create({
  baseURL,
  timeout: 15000,
});

http.interceptors.request.use((config) => {
  const token = authStorage.getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiErrorResponse>) => {
    if (error.response?.status === 401 && !error.config?.url?.includes('/auth/login')) {
      authStorage.clear();
      if (window.location.pathname !== '/login') {
        window.location.href = '/login';
      }
    }
    return Promise.reject(error);
  }
);

export function extractErrorMessage(err: unknown): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as ApiErrorResponse | undefined;
    if (data?.fieldErrors && Object.keys(data.fieldErrors).length > 0) {
      return Object.entries(data.fieldErrors)
        .map(([field, msg]) => `${field}: ${msg}`)
        .join(' | ');
    }
    if (data?.message) {
      return data.message;
    }
    if (err.code === 'ERR_NETWORK') {
      return 'Mất kết nối mạng tới máy chủ. Vui lòng kiểm tra Wi-Fi/4G và thử lại.';
    }
  }
  return err instanceof Error ? err.message : 'Đã xảy ra lỗi không xác định';
}
