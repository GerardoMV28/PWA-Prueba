const STORAGE_KEY = 'gestopago_api_url';
const RAW_DEFAULT_API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8081';

function normalizarUrl(raw) {
  const limpio = (raw || '').trim().replace(/\/$/, '');
  if (!limpio) return 'http://localhost:8081';
  if (/^https?:\/\//i.test(limpio)) return limpio;
  return `https://${limpio}`;
}

export function getApiBaseUrl() {
  const custom = localStorage.getItem(STORAGE_KEY);
  if (custom && custom.trim()) {
    return normalizarUrl(custom);
  }
  return normalizarUrl(RAW_DEFAULT_API_URL);
}

export function setApiBaseUrl(url) {
  if (!url || !url.trim()) {
    localStorage.removeItem(STORAGE_KEY);
  } else {
    localStorage.setItem(STORAGE_KEY, normalizarUrl(url));
  }
}
