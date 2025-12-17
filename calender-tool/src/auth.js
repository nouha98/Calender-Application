// src/auth.js
import { request, setToken } from './api.js';

export async function login(username, password) {
  const { token, user } = await request('/auth/login', {
      method: 'POST',
      body: { username, password },
      auth: false
  });
  // Store user timezone for later use (e.g., calendar rendering)
  if (user?.timezone) {
    try {
      localStorage.setItem('tz', user.timezone);
    } catch (e) {
      console.warn('[Login] Could not persist timezone', e);
    }
  }
  console.log('[DEBUG] Received token:', token);
  setToken(token);
  location.href = '/views/calendar.html';
}

export async function register(data) {
  await request('/auth/register', { method: 'POST', body: data, auth: false });
  // registration successful – redirect to login
  location.href = '/views/login.html';
}

export async function changePassword(oldPwd, newPwd, logoutFn = logout) {
  await request('/auth/change-password', {
      method: 'PUT',          // matches YAML
      body: { oldPassword: oldPwd, newPassword: newPwd }
  });
  alert('Password updated – please log in again');
  logoutFn();                   // forces re-login with new password
}

export function logout() {
  setToken(null);
  localStorage.removeItem('tz');
  // optional call to backend /auth/logout
  return request('/auth/logout', { method: 'POST' }).finally(() =>
    location.href = '/views/login.html');
}


