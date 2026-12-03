import axios from 'axios';
import { getApiBaseUrl } from '../config/apiConfig';

export const TOKEN_KEY = 'gestopago_jwt';
export const REFRESH_KEY = 'gestopago_refresh_jwt';

export const apiClient = axios.create({
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json'
  }
});

// Single-flight refresh promise para evitar múltiples llamadas simultáneas ante 401
let refreshInFlight = null;

apiClient.interceptors.request.use((config) => {
  config.baseURL = getApiBaseUrl();
  const token = localStorage.getItem(TOKEN_KEY);
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    const status = error?.response?.status;
    const isAuthEndpoint = originalRequest?.url?.startsWith('/auth/login')
      || originalRequest?.url?.startsWith('/auth/verify-2fa')
      || originalRequest?.url?.startsWith('/auth/refresh')
      || originalRequest?.url?.startsWith('/auth/register');

    const esAuthPropioExpirado = error?.response?.data?.codigo === 'UNAUTHORIZED';
    if (status === 401 && esAuthPropioExpirado && !originalRequest?._retry && !isAuthEndpoint) {
      const refreshToken = localStorage.getItem(REFRESH_KEY);
      if (refreshToken) {
        originalRequest._retry = true;
        try {
          if (!refreshInFlight) {
            refreshInFlight = axios
              .post(`${getApiBaseUrl()}/auth/refresh`, { refreshToken }, { headers: { 'Content-Type': 'application/json' } })
              .then((res) => {
                const { accessToken, refreshToken: nextRefresh } = res.data;
                localStorage.setItem(TOKEN_KEY, accessToken);
                if (nextRefresh) localStorage.setItem(REFRESH_KEY, nextRefresh);
                window.dispatchEvent(new Event('gestopago:session-refreshed'));
                return accessToken;
              })
              .finally(() => {
                refreshInFlight = null;
              });
          }
          const newAccessToken = await refreshInFlight;
          originalRequest.headers.Authorization = `Bearer ${newAccessToken}`;
          return apiClient(originalRequest);
        } catch {
          localStorage.removeItem(TOKEN_KEY);
          localStorage.removeItem(REFRESH_KEY);
          localStorage.removeItem('gestopago_user');
          window.dispatchEvent(new Event('gestopago:session-expired'));
        }
      }
    }
    return Promise.reject(error);
  }
);

export function extraerMensajeError(error) {
  const data = error?.response?.data;
  if (!data) {
    return error?.message || 'No fue posible conectar con el servidor.';
  }
  if (data.detalles && typeof data.detalles === 'object') {
    return Object.values(data.detalles).join(' • ');
  }
  return data.detalle || data.mensaje || data.message || 'Ocurrió un error al procesar la solicitud.';
}

export const authApi = {
  register: (payload) => apiClient.post('/auth/register', payload).then((r) => r.data),
  login: (payload) => apiClient.post('/auth/login', payload).then((r) => r.data),
  verify2Fa: (payload) => apiClient.post('/auth/verify-2fa', payload).then((r) => r.data),
  refresh: (refreshToken) => apiClient.post('/auth/refresh', { refreshToken }).then((r) => r.data),
  confirm2Fa: (totpCode) => apiClient.post('/auth/confirm-2fa', { totpCode }).then((r) => r.data),
  me: () => apiClient.get('/auth/me').then((r) => r.data),
  logout: () => apiClient.post('/auth/logout').then((r) => r.data)
};

export const catalogosApi = {
  generos: () => apiClient.get('/v1/catalogos/generos').then((r) => r.data),
  nacionalidades: () => apiClient.get('/v1/catalogos/nacionalidades').then((r) => r.data),
  estadosCiviles: () => apiClient.get('/v1/catalogos/estados-civiles').then((r) => r.data),
  entidades: () => apiClient.get('/v1/catalogos/entidades').then((r) => r.data),
  municipios: (clave) => apiClient.get(`/v1/catalogos/municipios/${clave}`).then((r) => r.data),
  profesiones: () => apiClient.get('/v1/catalogos/profesiones').then((r) => r.data),
  montosOperacion: () => apiClient.get('/v1/catalogos/montos-operacion').then((r) => r.data)
};

export const clientesApi = {
  editarPerfil: (payload) => apiClient.patch('/v1/clientes', payload).then((r) => r.data)
};

export const productosApi = {
  obtenerCatalogo: () => apiClient.get('/productos').then((r) => r.data)
};

export const transaccionesApi = {
  validarReferencia: (payload) => apiClient.post('/transacciones/validar-referencia', payload).then((r) => r.data),
  pagar: (payload, confirmationToken) =>
    apiClient
      .post('/transacciones/pagar', payload, {
        headers: confirmationToken ? { 'X-Confirmation-Token': confirmationToken } : {}
      })
      .then((r) => r.data),
  misTransacciones: (params = {}) => apiClient.get('/transacciones/mis-transacciones', { params }).then((r) => r.data),
  detalleFolio: (folio) => apiClient.get(`/transacciones/mis-transacciones/${folio}`).then((r) => r.data)
};
