const ACCESS_TOKEN_KEY = 'smartship_admin_access_token';
const REFRESH_TOKEN_KEY = 'smartship_admin_refresh_token';
const USER_KEY = 'smartship_admin_user';

// Legacy keys previously scattered across pages
const LEGACY_KEYS = ['token', 'adminToken', 'accessToken'];

export function getAccessToken() {
  return localStorage.getItem(ACCESS_TOKEN_KEY);
}

export function getRefreshToken() {
  return localStorage.getItem(REFRESH_TOKEN_KEY);
}

export function getAuthUser() {
  const raw = localStorage.getItem(USER_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

export function setSession({ token, refreshToken, user }) {
  if (token) {
    localStorage.setItem(ACCESS_TOKEN_KEY, token);
  }
  if (refreshToken) {
    localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  }
  if (user) {
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  }
}

export function clearSession() {
  localStorage.removeItem(ACCESS_TOKEN_KEY);
  localStorage.removeItem(REFRESH_TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
  LEGACY_KEYS.forEach((k) => localStorage.removeItem(k));
}

export function isAdminAuthenticated() {
  const token = getAccessToken();
  const user = getAuthUser();
  return Boolean(token && user && String(user.role || '').toUpperCase() === 'ADMIN');
}
