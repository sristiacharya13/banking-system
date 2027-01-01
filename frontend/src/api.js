// Shared fetch helper: credentials + CSRF header for mutations + JSON error message.
export default async function apiRequest(url, options = {}) {
  const method = (options.method || 'GET').toUpperCase();
  const headers = { ...(options.headers || {}) };
  if (options.body !== undefined && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json';
  }
  if (method !== 'GET') {
    const token = document.cookie.match(/XSRF-TOKEN=([^;]+)/)?.[1];
    if (token) headers['X-XSRF-TOKEN'] = token;
  }

  const res = await fetch(url, { ...options, method, headers, credentials: 'same-origin' });
  if (!res.ok) {
    let message = `Request failed with status ${res.status}`;
    let data = null;
    try {
      data = await res.json();
      if (data && data.message) message = data.message;
    } catch {
      // non-JSON error body
    }
    const error = new Error(message);
    error.status = res.status;
    error.data = data;
    throw error;
  }
  if (res.status === 204) return null;
  return res.json();
}
