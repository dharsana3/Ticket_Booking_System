import apiClient from './client.js';

export const authApi = {
  login: (payload) => apiClient.post('/auth/login', payload),
  register: (payload) => apiClient.post('/auth/register', payload),
};

export const eventsApi = {
  list: (params) => apiClient.get('/events', { params }),
  upcoming: (params) => apiClient.get('/events/upcoming', { params }),
  get: (id) => apiClient.get(`/events/${id}`),
};

export const seatsApi = {
  getSeatMap: (eventId) => apiClient.get(`/seats/events/${eventId}`),
};

export const bookingsApi = {
  hold: (payload) => apiClient.post('/bookings/hold', payload),
  confirm: (payload) => apiClient.post('/bookings/confirm', payload),
  releaseHold: (holdToken) => apiClient.delete(`/bookings/hold/${holdToken}`),
  myBookings: (params) => apiClient.get('/bookings/me', { params }),
  get: (reference) => apiClient.get(`/bookings/${reference}`),
};

export const adminApi = {
  createEvent: (payload) => apiClient.post('/admin/events', payload),
  updateEvent: (id, payload) => apiClient.put(`/admin/events/${id}`, payload),
  cancelEvent: (id) => apiClient.post(`/admin/events/${id}/cancel`),
  deleteEvent: (id) => apiClient.delete(`/admin/events/${id}`),
};
