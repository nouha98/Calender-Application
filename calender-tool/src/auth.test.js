// auth.test.js
import { test, expect, describe, beforeEach, afterEach, vi } from 'vitest';
import { login, register, changePassword, logout } from './auth';
import * as api from './api';

// Mock the entire api module
vi.mock('./api', () => ({
  request: vi.fn(),
  setToken: vi.fn(),
}));

describe('auth.js', () => {
  // Mock browser-specific features
  beforeEach(() => {
    vi.spyOn(window, 'localStorage', 'get').mockReturnValue({
      setItem: vi.fn(),
      removeItem: vi.fn(),
    });
    // Mock window.location
    Object.defineProperty(window, 'location', {
      writable: true,
      value: { href: '' },
    });
    // Mock window.alert
    window.alert = vi.fn();
    // Clear all mocks before each test
    vi.clearAllMocks();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  // --- Test login() ---
  describe('login', () => {
    test('should set token, store timezone, and redirect on successful login', async () => {
      const mockToken = 'fake_token';
      const mockUser = { timezone: 'America/New_York' };
      api.request.mockResolvedValue({ token: mockToken, user: mockUser });

      await login('user', 'pass');

      expect(api.request).toHaveBeenCalledWith('/auth/login', {
        method: 'POST',
        body: { username: 'user', password: 'pass' },
        auth: false,
      });
      expect(localStorage.setItem).toHaveBeenCalledWith('tz', mockUser.timezone);
      expect(api.setToken).toHaveBeenCalledWith(mockToken);
      expect(window.location.href).toBe('/views/calendar.html');
    });

    test('should proceed without storing timezone if not provided', async () => {
      const mockToken = 'fake_token';
      const mockUser = { timezone: null }; // No timezone
      api.request.mockResolvedValue({ token: mockToken, user: mockUser });

      await login('user', 'pass');

      expect(localStorage.setItem).not.toHaveBeenCalled();
      expect(api.setToken).toHaveBeenCalledWith(mockToken);
      expect(window.location.href).toBe('/views/calendar.html');
    });

    test('should handle localStorage errors gracefully', async () => {
      const mockToken = 'fake_token';
      const mockUser = { timezone: 'America/New_York' };
      api.request.mockResolvedValue({ token: mockToken, user: mockUser });
      localStorage.setItem.mockImplementation(() => {
        throw new Error('Storage full');
      });

      // The function should still complete without crashing
      await login('user', 'pass');

      expect(api.setToken).toHaveBeenCalledWith(mockToken);
      expect(window.location.href).toBe('/views/calendar.html');
    });
  });

  // --- Test register() ---
  describe('register', () => {
    test('should call register endpoint and redirect to login', async () => {
      const registerData = { username: 'newuser', password: 'newpass' };
      api.request.mockResolvedValue({}); // Simulate successful registration

      await register(registerData);

      expect(api.request).toHaveBeenCalledWith('/auth/register', {
        method: 'POST',
        body: registerData,
        auth: false,
      });
      expect(window.location.href).toBe('/views/login.html');
    });
  });

  // --- Test changePassword() ---
  describe('changePassword', () => {
    test('should call request, alert, and injected logout fn on success', async () => {
      api.request.mockResolvedValue({});
      const mockLogout = vi.fn();

      await changePassword('old', 'new', mockLogout);

      expect(api.request).toHaveBeenCalledWith('/auth/change-password', {
        method: 'PUT',
        body: { oldPassword: 'old', newPassword: 'new' },
      });
      expect(window.alert).toHaveBeenCalledWith('Password updated – please log in again');
      expect(mockLogout).toHaveBeenCalled();
    });
  });

  // --- Test logout() ---
  describe('logout', () => {
    test('should clear token, clear timezone, call logout endpoint, and redirect', async () => {
      api.request.mockResolvedValue({}); // Backend call succeeds

      await logout();

      expect(api.setToken).toHaveBeenCalledWith(null);
      expect(localStorage.removeItem).toHaveBeenCalledWith('tz');
      expect(api.request).toHaveBeenCalledWith('/auth/logout', { method: 'POST' });
      expect(window.location.href).toBe('/views/login.html');
    });

    test('should still redirect even if backend call fails', async () => {
      api.request.mockRejectedValue(new Error('Network Error')); // Backend call fails

      try {
        await logout();
      } catch (error) {
        // Expected error, do nothing or assert on the error if needed
        expect(error.message).toBe('Network Error');
      }

      expect(api.setToken).toHaveBeenCalledWith(null);
      expect(localStorage.removeItem).toHaveBeenCalledWith('tz');
      expect(window.location.href).toBe('/views/login.html');
    });
  });
});