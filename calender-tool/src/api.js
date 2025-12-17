// src/api.js
const BASE = 'http://localhost:8080';  
export function getToken() {
  const token = localStorage.getItem('token');
  console.log('[DEBUG] getToken() retrieved:', token);
  return token;
}

export function setToken(token) {
  if (token) {
    localStorage.setItem('token', token);
    console.log('[DEBUG] setToken() stored:', token);
  } else {
    localStorage.removeItem('token');
    console.log('[DEBUG] setToken() cleared token');
  }
}

/** wrapper around fetch that automatically injects JWT */
export async function request(path, {method = 'GET', body, auth = true} = {}) {
  const headers = { 'Content-Type': 'application/json' };
  const token = getToken()
  if (auth && token) {
    headers['Authorization'] = `Bearer ${token}`;
    console.log('[DEBUG] Sending token:', token);
  }
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
    // Send cookies / auth headers even for cross-origin requests
    credentials: 'include'
  });

  console.log('[DEBUG] Response status:', res.status);

  if (res.status === 401) { 
    console.warn('[DEBUG] Token rejected or missing – redirecting to login');
    setToken(null); 
    location.href = '/views/login.html';
   }
  if (!res.ok) throw new Error(await res.text() || `HTTP ${res.status}`);

  if (res.status === 204) return null;

  const ct = res.headers.get('content-type') || '';
  if (ct.includes('application/json')) {
    return res.json();
  } else {
    return res.text();
  }
}

// ---------- TAGS ----------
export const getTags   = () => request('/tags');
export const createTag = body => request('/tags',        { method: 'POST',   body, auth: true });
export const updateTag = (id, body) => request(`/tags/${id}`, { method: 'PUT',  body, auth: true });
export const deleteTag = id   => request(`/tags/${id}`,   { method: 'DELETE', auth: true });

// ---------- CURRENT USER ----------
export const getMe = () => request('/auth/me', { auth: true });

// ---------- CALENDAR SHARING ----------
export const shareCalendar = body => request('/calendar/shares', { method: 'POST', body, auth: true });
export const acceptInvite = token => request(`/calendar/shares/accept/${token}`, { method: 'POST', auth: true });
export const declineInvite = token => request(`/calendar/shares/decline/${token}`, { method: 'POST', auth: true });
export const revokeShare = shareId => request(`/calendar/shares/${shareId}`, { method: 'DELETE', auth: true });
export const getMyShares = () => request('/calendar/shares/my', { auth: true });
export const getSharedWithMe = () => request('/calendar/shares/shared-with-me', { auth: true });
export const getPendingInvites = () => request('/calendar/shares/pending-invites', { auth: true });

// ---------- NOTIFICATIONS ----------
export const getNotifications = () => request('/notifications', { auth: true });
export const getUnreadNotifications = () => request('/notifications/unread', { auth: true });
export const getUnreadCount = () => request('/notifications/unread/count', { auth: true });
export const markNotificationAsRead = id => request(`/notifications/${id}/read`, { method: 'POST', auth: true });
export const markAllNotificationsAsRead = () => request('/notifications/read-all', { method: 'POST', auth: true });

// ---------- AVAILABILITY & SCHEDULING ----------
export const checkAvailability = body => request('/availability/check', { method: 'POST', body, auth: true });
export const getSchedulingSuggestions = body => request('/availability/suggestions', { method: 'POST', body, auth: true });