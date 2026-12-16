import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import { AppRole, PRESET_USERS, UserProfile } from '../types/auth';

const STORAGE_KEY_USER = 'nirikshan_active_user';
export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api/v1').replace(/\/+$/, '');

/**
 * Role Simulator / Identity Switcher is strictly restricted to explicit
 * development or testing environments and is disabled in production builds.
 */
export const isRoleSimulatorEnabled = (): boolean =>
  import.meta.env.DEV || import.meta.env.VITE_ENABLE_ROLE_SIMULATOR === 'true';

export const getActiveUser = (): UserProfile => {
  try {
    const saved = localStorage.getItem(STORAGE_KEY_USER);
    if (saved) {
      const parsed = JSON.parse(saved) as UserProfile;
      if (parsed && parsed.role) {
        if (!isRoleSimulatorEnabled() && parsed.token?.startsWith('mock-jwt-')) {
          return PRESET_USERS.guest_public;
        }
        return parsed;
      }
    }
  } catch {
    // ignore malformed storage
  }
  return PRESET_USERS.guest_public;
};

export const setActiveUser = (user: UserProfile) => {
  if (user.role !== 'GUEST' && user.token?.startsWith('mock-jwt-') && !isRoleSimulatorEnabled()) {
    throw new Error('Role simulator is disabled in production.');
  }
  localStorage.setItem(STORAGE_KEY_USER, JSON.stringify(user));
  window.dispatchEvent(new Event('nirikshan_user_changed'));
};

export const logoutToGuest = () => {
  localStorage.removeItem(STORAGE_KEY_USER);
  window.dispatchEvent(new Event('nirikshan_user_changed'));
};

export interface ServerIdentityResponse {
  subject: string;
  role: AppRole;
  state?: string | null;
  district?: string | null;
  nationwideAccess: boolean;
  authorized: boolean;
}

const ROLE_DISPLAY_NAMES: Record<AppRole, string> = {
  NIRIKSHAN_ADMIN: 'Ministry Admin',
  RISK_ANALYST: 'State Risk Analyst',
  DISTRICT_REVIEWER: 'District Reviewer',
  FIELD_INSPECTOR: 'Field Inspector',
  GUEST: 'Public Citizen',
};

/**
 * Authenticates a government bearer token against the authoritative backend /auth/me endpoint.
 * Role and jurisdiction are determined strictly from the server-side JWT claims.
 */
export const authenticateGovernmentToken = async (rawToken: string): Promise<UserProfile> => {
  const token = rawToken.trim();
  if (!token) {
    throw new Error('Authentication token is required.');
  }
  const response = await axios.get<ServerIdentityResponse>(`${API_BASE_URL}/auth/me`, {
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
    timeout: 15000,
  });

  const data = response.data;
  if (!data || !data.role || data.role === 'GUEST' || !data.authorized) {
    throw new Error('Caller is not authorized for internal government access.');
  }

  const badge = data.nationwideAccess
    ? 'Nationwide Authority'
    : data.district
    ? `District: ${data.district}${data.state ? `, ${data.state}` : ''}`
    : data.state
    ? `State: ${data.state}`
    : 'Authorized Officer';

  const profile: UserProfile = {
    id: data.subject || 'authenticated-officer',
    name: `${ROLE_DISPLAY_NAMES[data.role] || data.role}${data.district ? ` (${data.district})` : data.state ? ` (${data.state})` : ''}`,
    role: data.role,
    state: data.state || undefined,
    district: data.district || undefined,
    nationwideAccess: data.nationwideAccess,
    token,
    badge,
  };

  localStorage.setItem(STORAGE_KEY_USER, JSON.stringify(profile));
  window.dispatchEvent(new Event('nirikshan_user_changed'));
  return profile;
};

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 30000,
});

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const user = getActiveUser();
  if (user && user.token) {
    config.headers.set('Authorization', `Bearer ${user.token}`);
  }

  // Attach correlation ID for end-to-end traceability
  const correlationId = 'corr-' + Math.random().toString(36).substring(2, 11) + '-' + Date.now();
  config.headers.set('X-Correlation-ID', correlationId);

  return config;
});

apiClient.interceptors.response.use(
  (response) => {
    const ct = String(response.headers?.['content-type'] || '');
    if (ct.includes('text/html') || (typeof response.data === 'string' && response.data.trimStart().startsWith('<'))) {
      return Promise.reject(new Error('Received HTML instead of JSON API response.'));
    }
    return response;
  },
  (error: AxiosError<{ message?: string; error?: string }>) => {
    const status = error.response?.status;
    const message = error.response?.data?.message || error.response?.data?.error || error.message;
    console.error(`[API Error ${status}]:`, message);
    return Promise.reject(error);
  }
);
