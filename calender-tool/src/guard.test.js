// calender-tool/src/guard.test.js
import { describe, test, expect, vi, beforeEach, afterEach } from 'vitest';
import * as api from './api';

vi.mock('./api', () => ({
  getToken: vi.fn(),
}));

describe('guard.js', () => {
  let initialLocation;

  beforeEach(() => {
    initialLocation = window.location;
    delete window.location;
    window.location = { href: '', assign: vi.fn() };
  });

  afterEach(() => {
    window.location = initialLocation;
    vi.resetModules(); // Important to re-evaluate the module
  });

  test('should not redirect if token exists', async () => {
    api.getToken.mockReturnValue('some-token');
    await import('./guard.js');
    expect(window.location.href).not.toBe('/views/login.html');
  });

  test('should redirect to login if no token exists', async () => {
    api.getToken.mockReturnValue(null);
    await import('./guard.js');
    expect(window.location.href).toBe('/views/login.html');
  });
});
