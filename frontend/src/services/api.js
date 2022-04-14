import axios from 'axios';

const API_URL = 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

export const adminApi = {
  getStats: () => api.get('/admin/stats').then(res => res.data),
  getAlerts: (limit = 50) => api.get(`/admin/alerts?limit=${limit}`).then(res => res.data),
  getPlayerDetails: (playerId) => api.get(`/admin/player/${playerId}`).then(res => res.data),
  banPlayer: (playerId) => api.post(`/admin/ban/${playerId}`).then(res => res.data),
  unbanPlayer: (playerId) => api.post(`/admin/unban/${playerId}`).then(res => res.data),
  getHeatmap: () => api.get('/admin/heatmap').then(res => res.data),
};

export const simulationApi = {
  triggerSimulation: (count = 10, includeCheaters = true) => 
    api.post(`/events/simulate?count=${count}&includeCheaters=${includeCheaters}`).then(res => res.data),
};

export default api;
