// Small wrapper around fetch for the VIT-Connect backend.
// The server address comes from EXPO_PUBLIC_API_URL in mobile/.env (your laptop's Wi-Fi IP).

export const API_URL = (process.env.EXPO_PUBLIC_API_URL || 'http://localhost:8080').replace(/\/$/, '');
export const WS_URL = API_URL.replace(/^http/, 'ws') + '/ws';

let token = null;
let onUnauthorized = () => {};

export function setToken(value) {
  token = value;
}

/** Called when the server says our token is no longer valid (e.g. expired), so the app can log out. */
export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler;
}

/** An error from the API, carrying the server's message and field errors (RFC 9457 problem details). */
export class ApiError extends Error {
  constructor(status, detail, fieldErrors) {
    super(detail);
    this.status = status;
    this.fieldErrors = fieldErrors || {};
  }
}

export async function api(path, { method = 'GET', body } = {}) {
  let res;
  try {
    res = await fetch(API_URL + path, {
      method,
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (e) {
    throw new ApiError(0, `Can't reach the server at ${API_URL}. Is the backend running and on the same Wi-Fi?`);
  }
  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    if (res.status === 401 && token) onUnauthorized();
    throw new ApiError(res.status, data?.detail || `Request failed (${res.status})`, data?.errors);
  }
  return data;
}

/** Builds "?a=1&b=2", skipping empty values. */
export function query(params) {
  const parts = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`);
  return parts.length ? `?${parts.join('&')}` : '';
}
