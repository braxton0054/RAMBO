import { createApiClient, MAIN_DOMAIN } from '@ramobo/shared';

export const TOKEN_KEY = 'ramobo_token';
export const SCHOOL_KEY = 'ramobo_school_id';

export const tokenStore = {
  get(): string | null {
    try {
      return window.localStorage.getItem(TOKEN_KEY);
    } catch {
      return null;
    }
  },
  set(token: string) {
    window.localStorage.setItem(TOKEN_KEY, token);
  },
  clear() {
    window.localStorage.removeItem(TOKEN_KEY);
  },
};

export function resolveApiBase(): string {
  const envBase = (import.meta.env.VITE_API_BASE as string | undefined)?.replace(/\/+$/, '');
  if (envBase) {
    return envBase;
  }
  const { protocol, hostname, port } = window.location;
  const isNativeShell =
    protocol === 'capacitor:' ||
    protocol === 'tauri:' ||
    hostname === 'tauri.localhost' ||
    hostname.endsWith('.tauri.localhost') ||
    ((protocol === 'https:' || protocol === 'http:') && hostname === 'localhost' && port === '');
  return isNativeShell ? MAIN_DOMAIN : '';
}

export const API_BASE = resolveApiBase();

export const api = createApiClient({
  baseUrl: API_BASE,
  getToken: () => tokenStore.get(),
});
