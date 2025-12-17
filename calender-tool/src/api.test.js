import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { request, getToken, setToken, getTags, getMe, shareCalendar, getUnreadCount, checkAvailability, getSchedulingSuggestions } from './api.js';

// Mock fetch globally
global.fetch = vi.fn();

describe('API Module', () => {
    beforeEach(() => {
        // Clear localStorage
        global.localStorage = {
            getItem: vi.fn(),
            setItem: vi.fn(),
            removeItem: vi.fn()
        };

        // Reset fetch mock
        global.fetch.mockClear();
    });

    afterEach(() => {
        vi.clearAllMocks();
    });

    describe('Token Management', () => {
        it('should get token from localStorage', () => {
            global.localStorage.getItem.mockReturnValue('test-token');
            
            const token = getToken();
            
            expect(global.localStorage.getItem).toHaveBeenCalledWith('token');
            expect(token).toBe('test-token');
        });

        it('should set token in localStorage', () => {
            setToken('new-token');
            
            expect(global.localStorage.setItem).toHaveBeenCalledWith('token', 'new-token');
        });

        it('should clear token when setting null', () => {
            setToken(null);
            
            expect(global.localStorage.removeItem).toHaveBeenCalledWith('token');
        });
    });

    describe('Request Function', () => {
        it('should make GET request with default options', async () => {
            const mockResponse = { data: 'test' };
            global.fetch.mockResolvedValue({
                ok: true,
                json: () => Promise.resolve(mockResponse),
                headers: { get: () => 'application/json' }
            });
            global.localStorage.getItem.mockReturnValue('test-token');

            const result = await request('/test-endpoint');

            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/test-endpoint',
                expect.objectContaining({
                    method: 'GET',
                    headers: expect.objectContaining({
                        'Content-Type': 'application/json',
                        'Authorization': 'Bearer test-token'
                    }),
                    credentials: 'include'
                })
            );
            expect(result).toEqual(mockResponse);
        });

        it('should make POST request with body', async () => {
            const mockResponse = { success: true };
            const requestBody = { name: 'test' };
            
            global.fetch.mockResolvedValue({
                ok: true,
                json: () => Promise.resolve(mockResponse),
                headers: { get: () => 'application/json' }
            });
            global.localStorage.getItem.mockReturnValue('test-token');

            const result = await request('/test-endpoint', {
                method: 'POST',
                body: requestBody
            });

            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/test-endpoint',
                expect.objectContaining({
                    method: 'POST',
                    body: JSON.stringify(requestBody)
                })
            );
            expect(result).toEqual(mockResponse);
        });

        it('should handle 401 unauthorized response', async () => {
            global.fetch.mockResolvedValue({
                ok: false,
                status: 401,
                text: () => Promise.resolve('Unauthorized')
            });
            global.localStorage.getItem.mockReturnValue('test-token');
            
            // Mock location.href
            delete window.location;
            window.location = { href: '' };

            await expect(request('/test-endpoint')).rejects.toThrow('Unauthorized');
            expect(global.localStorage.removeItem).toHaveBeenCalledWith('token');
            expect(window.location.href).toBe('/views/login.html');
        });

        it('should handle non-ok responses', async () => {
            global.fetch.mockResolvedValue({
                ok: false,
                status: 500,
                text: () => Promise.resolve('Server Error')
            });

            await expect(request('/test-endpoint')).rejects.toThrow('Server Error');
        });

        it('should return text for non-JSON responses', async () => {
            global.fetch.mockResolvedValue({
                ok: true,
                text: () => Promise.resolve('plain text response'),
                headers: { get: () => 'text/plain' }
            });

            const result = await request('/test-endpoint');
            expect(result).toBe('plain text response');
        });

        it('should handle 204 No Content response', async () => {
            global.fetch.mockResolvedValue({
                ok: true,
                status: 204,
                headers: { get: () => null }
            });

            const result = await request('/test-endpoint');
            expect(result).toBe(null);
        });
    });

    describe('API Functions', () => {
        beforeEach(() => {
            global.fetch.mockResolvedValue({
                ok: true,
                json: () => Promise.resolve({}),
                headers: { get: () => 'application/json' }
            });
            global.localStorage.getItem.mockReturnValue('test-token');
        });

        it('should call getTags endpoint', async () => {
            await getTags();
            
            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/tags',
                expect.any(Object)
            );
        });

        it('should call getMe endpoint', async () => {
            await getMe();
            
            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/auth/me',
                expect.any(Object)
            );
        });

        it('should call shareCalendar endpoint', async () => {
            const shareData = { username: 'testuser', permission: 'VIEW_ONLY' };
            
            await shareCalendar(shareData);
            
            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/calendar/shares',
                expect.objectContaining({
                    method: 'POST',
                    body: JSON.stringify(shareData)
                })
            );
        });

        it('should call getUnreadCount endpoint with correct path', async () => {
            await getUnreadCount();
            
            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/notifications/unread/count',
                expect.any(Object)
            );
        });

        it('should call checkAvailability endpoint', async () => {
            const availabilityData = {
                startTime: '2024-01-01T00:00:00Z',
                endTime: '2024-01-01T23:59:59Z',
                usernames: ['user1', 'user2'],
                durationMinutes: 60
            };
            
            await checkAvailability(availabilityData);
            
            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/availability/check',
                expect.objectContaining({
                    method: 'POST',
                    body: JSON.stringify(availabilityData)
                })
            );
        });

        it('should call getSchedulingSuggestions endpoint', async () => {
            const availabilityData = {
                startTime: '2024-01-01T00:00:00Z',
                endTime: '2024-01-01T23:59:59Z',
                usernames: ['user1', 'user2'],
                durationMinutes: 60
            };
            
            await getSchedulingSuggestions(availabilityData);
            
            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/availability/suggestions',
                expect.objectContaining({
                    method: 'POST',
                    body: JSON.stringify(availabilityData)
                })
            );
        });
    });

    describe('Error Handling', () => {
        it('should handle network errors', async () => {
            global.fetch.mockRejectedValue(new Error('Network error'));

            await expect(request('/test-endpoint')).rejects.toThrow('Network error');
        });

        it('should handle JSON parsing errors in error responses', async () => {
            global.fetch.mockResolvedValue({
                ok: false,
                status: 400,
                text: () => Promise.resolve('Invalid JSON {')
            });

            await expect(request('/test-endpoint')).rejects.toThrow('Invalid JSON {');
        });

        it('should handle empty error responses', async () => {
            global.fetch.mockResolvedValue({
                ok: false,
                status: 500,
                text: () => Promise.resolve('')
            });

            await expect(request('/test-endpoint')).rejects.toThrow('HTTP 500');
        });
    });

    describe('Authentication', () => {
        it('should not include auth header when auth is false', async () => {
            global.fetch.mockResolvedValue({
                ok: true,
                json: () => Promise.resolve({}),
                headers: { get: () => 'application/json' }
            });

            await request('/test-endpoint', { auth: false });

            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/test-endpoint',
                expect.objectContaining({
                    headers: expect.not.objectContaining({
                        'Authorization': expect.any(String)
                    })
                })
            );
        });

        it('should not include auth header when no token exists', async () => {
            global.localStorage.getItem.mockReturnValue(null);
            global.fetch.mockResolvedValue({
                ok: true,
                json: () => Promise.resolve({}),
                headers: { get: () => 'application/json' }
            });

            await request('/test-endpoint');

            expect(global.fetch).toHaveBeenCalledWith(
                'http://localhost:8080/test-endpoint',
                expect.objectContaining({
                    headers: expect.not.objectContaining({
                        'Authorization': expect.any(String)
                    })
                })
            );
        });
    });
});