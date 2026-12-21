import axios from 'axios';
import {
  clearSession,
  getAccessToken,
  getRefreshToken,
  getAuthUser,
  setSession,
} from './authStorage';

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

export const AUTH_EXPIRED_EVENT = 'smartship:auth-expired';

const PUBLIC_AUTH_PATHS = ['/auth/login', '/auth/register', '/auth/refresh'];

const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30000,
});

let isRefreshing = false;
let pendingQueue = [];

function processQueue(error, newToken = null) {
  pendingQueue.forEach(({ resolve, reject }) => {
    if (error) {
      reject(error);
    } else {
      resolve(newToken);
    }
  });
  pendingQueue = [];
}

function isPublicAuthPath(url = '') {
  return PUBLIC_AUTH_PATHS.some((path) => url.includes(path));
}

api.interceptors.request.use((config) => {
  if (!isPublicAuthPath(config.url)) {
    const token = getAccessToken();
    if (token) {
      config.headers = config.headers || {};
      config.headers.Authorization = `Bearer ${token}`;
    }
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    const status = error.response?.status;

    if (
      status !== 401 ||
      !originalRequest ||
      originalRequest._retry ||
      isPublicAuthPath(originalRequest.url)
    ) {
      return Promise.reject(error);
    }

    const refreshToken = getRefreshToken();
    if (!refreshToken) {
      clearSession();
      window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
      return Promise.reject(error);
    }

    if (isRefreshing) {
      return new Promise((resolve, reject) => {
        pendingQueue.push({ resolve, reject });
      }).then((newToken) => {
        originalRequest.headers = originalRequest.headers || {};
        originalRequest.headers.Authorization = `Bearer ${newToken}`;
        return api(originalRequest);
      });
    }

    originalRequest._retry = true;
    isRefreshing = true;

    try {
      const { data } = await axios.post(`${API_BASE_URL}/auth/refresh`, {
        refreshToken,
      });

      const newToken = data.token;
      const newRefreshToken = data.refreshToken || refreshToken;
      if (!newToken) {
        throw new Error('Refresh response missing access token');
      }

      const existingUser = getAuthUser();
      setSession({
        token: newToken,
        refreshToken: newRefreshToken,
        user: existingUser || {
          id: data.id,
          fullName: data.fullName,
          phoneNumber: data.phoneNumber,
          role: data.role,
        },
      });

      processQueue(null, newToken);

      originalRequest.headers = originalRequest.headers || {};
      originalRequest.headers.Authorization = `Bearer ${newToken}`;
      return api(originalRequest);
    } catch (refreshError) {
      processQueue(refreshError, null);
      clearSession();
      window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
      return Promise.reject(refreshError);
    } finally {
      isRefreshing = false;
    }
  },
);

export function unwrapPage(data) {
  if (Array.isArray(data)) {
    return {
      content: data,
      totalElements: data.length,
      totalPages: 1,
      page: 0,
      size: data.length,
    };
  }
  if (data && Array.isArray(data.content)) {
    return {
      content: data.content,
      totalElements: data.totalElements ?? data.content.length,
      totalPages: data.totalPages ?? 1,
      page: data.number ?? 0,
      size: data.size ?? data.content.length,
    };
  }
  return {
    content: [],
    totalElements: 0,
    totalPages: 1,
    page: 0,
    size: 0,
  };
}

export function extractApiError(error, fallback = 'Đã xảy ra lỗi hệ thống') {
  return (
    error?.response?.data?.message ||
    error?.message ||
    fallback
  );
}

export default api;
