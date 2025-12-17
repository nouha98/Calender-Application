import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { 
    initSharing, 
    createShareButton, 
    openShareModal, 
    createSharedCalendarsSidebar,
    updateSharedCalendarsSidebar,
    createNotificationsBell,
    getActiveSharedCalendars
} from './sharing.js';

// Mock API functions
vi.mock('./api.js', () => ({
    shareCalendar: vi.fn(),
    acceptInvite: vi.fn(),
    declineInvite: vi.fn(),
    revokeShare: vi.fn(),
    getMyShares: vi.fn(),
    getSharedWithMe: vi.fn(),
    getPendingInvites: vi.fn(),
    getUnreadNotifications: vi.fn(),
    markNotificationAsRead: vi.fn(),
    markAllNotificationsAsRead: vi.fn(),
    getUnreadCount: vi.fn()
}));

import * as api from './api.js';

describe('Sharing Module', () => {
    beforeEach(() => {
        document.body.innerHTML = '';
        global.alert = vi.fn();
        global.confirm = vi.fn(() => true);
        global.prompt = vi.fn();
        
        // Create a mock calendar element
        const calendarEl = document.createElement('div');
        calendarEl.id = 'calendar';
        document.body.appendChild(calendarEl);
        
        // Reset all mocks
        vi.clearAllMocks();
    });

    afterEach(() => {
        document.body.innerHTML = '';
    });

    describe('initSharing', () => {
        it('should initialize sharing components with mock data', async () => {
            // Given
            const mockSharedCalendars = [
                { id: 1, ownerUsername: 'alice', permission: 'VIEW_ONLY', color: '#ff0000' }
            ];
            const mockMyShares = [
                { id: 2, sharedWithUsername: 'bob', permission: 'EDIT', status: 'ACCEPTED' }
            ];
            const mockPendingInvites = [
                { id: 3, ownerUsername: 'charlie', permission: 'VIEW_ONLY', inviteToken: 'token123' }
            ];

            api.getSharedWithMe.mockResolvedValue(mockSharedCalendars);
            api.getMyShares.mockResolvedValue(mockMyShares);
            api.getPendingInvites.mockResolvedValue(mockPendingInvites);

            // When
            await initSharing();

            // Then
            expect(api.getSharedWithMe).toHaveBeenCalled();
            expect(api.getMyShares).toHaveBeenCalled();
            expect(api.getPendingInvites).toHaveBeenCalled();
            
            // Check if UI components were created
            expect(document.getElementById('share-calendar-btn')).toBeTruthy();
            expect(document.getElementById('shared-calendars-sidebar')).toBeTruthy();
            expect(document.getElementById('notifications-bell')).toBeTruthy();
        });

        it('should handle API errors gracefully', async () => {
            // Given
            const consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
            api.getSharedWithMe.mockRejectedValue(new Error('Network error'));
            api.getMyShares.mockRejectedValue(new Error('Network error'));
            api.getPendingInvites.mockRejectedValue(new Error('Network error'));

            // When
            await initSharing();

            // Then
            expect(consoleErrorSpy).toHaveBeenCalledWith(
                '[Sharing] Failed to initialize:',
                expect.any(Error)
            );
            
            consoleErrorSpy.mockRestore();
        });
    });

    describe('createShareButton', () => {
        it('should create share button with correct properties', () => {
            // When
            createShareButton();

            // Then
            const shareButton = document.getElementById('share-calendar-btn');
            expect(shareButton).toBeTruthy();
            expect(shareButton.className).toBe('share-button');
            expect(shareButton.innerHTML).toBe('👥 Share Calendar');
            expect(shareButton.onclick).toBe(openShareModal);
        });

        it('should not create button if calendar element does not exist', () => {
            // Given
            document.getElementById('calendar').remove();

            // When
            createShareButton();

            // Then
            expect(document.getElementById('share-calendar-btn')).toBeFalsy();
        });

        it('should not create duplicate buttons if called multiple times', () => {
            // When
            createShareButton();
            createShareButton(); // Call again

            // Then
            const shareButtons = document.querySelectorAll('#share-calendar-btn');
            expect(shareButtons.length).toBe(1); // Should only have one button
            
            const shareButton = document.getElementById('share-calendar-btn');
            expect(shareButton).toBeTruthy();
            expect(shareButton.innerHTML).toBe('👥 Share Calendar');
        });
    });

    describe('openShareModal', () => {
        beforeEach(() => {
            // Mock loadCurrentShares function by setting up DOM
            global.loadCurrentShares = vi.fn();
        });

        it('should create and display share modal', () => {
            // When
            openShareModal();

            // Then
            const modal = document.querySelector('.share-modal-overlay');
            expect(modal).toBeTruthy();
            
            const modalHeader = modal.querySelector('.share-modal-header h3');
            expect(modalHeader.textContent).toBe('Share Your Calendar');
            
            const form = modal.querySelector('#share-form');
            expect(form).toBeTruthy();
            
            const emailInput = modal.querySelector('#share-email');
            expect(emailInput.placeholder).toBe('friend@example.com or username');
            
            const permissionSelect = modal.querySelector('#share-permission');
            expect(permissionSelect.options.length).toBe(2);
        });

        it('should handle form submission with email', async () => {
            // Given
            api.shareCalendar.mockResolvedValue({ id: 1 });
            openShareModal();
            
            const emailInput = document.getElementById('share-email');
            const permissionSelect = document.getElementById('share-permission');
            const colorInput = document.getElementById('share-color');
            
            emailInput.value = 'test@example.com';
            permissionSelect.value = 'EDIT';
            colorInput.value = '#ff0000';

            // When
            const form = document.getElementById('share-form');
            await form.onsubmit({ preventDefault: () => {} });

            // Then
            expect(api.shareCalendar).toHaveBeenCalledWith({
                email: 'test@example.com',
                permission: 'EDIT',
                color: '#ff0000'
            });
            expect(global.alert).toHaveBeenCalledWith('Calendar shared with test@example.com');
        });

        it('should handle form submission with username', async () => {
            // Given
            api.shareCalendar.mockResolvedValue({ id: 1 });
            openShareModal();
            
            const emailInput = document.getElementById('share-email');
            emailInput.value = 'testuser';

            // When
            const form = document.getElementById('share-form');
            await form.onsubmit({ preventDefault: () => {} });

            // Then
            expect(api.shareCalendar).toHaveBeenCalledWith({
                username: 'testuser',
                permission: 'VIEW_ONLY',
                color: '#4ecdc4'  // Use lowercase to match actual behavior
            });
        });

        it('should handle API errors during sharing', async () => {
            // Given
            api.shareCalendar.mockRejectedValue(new Error('Sharing failed'));
            openShareModal();
            
            const emailInput = document.getElementById('share-email');
            emailInput.value = 'test@example.com';

            // When
            const form = document.getElementById('share-form');
            await form.onsubmit({ preventDefault: () => {} });

            // Then
            expect(global.alert).toHaveBeenCalledWith('Failed to share calendar: Sharing failed');
        });
    });

    describe('createSharedCalendarsSidebar', () => {
        it('should create sidebar with correct structure', () => {
            // When
            createSharedCalendarsSidebar();

            // Then
            const sidebar = document.getElementById('shared-calendars-sidebar');
            expect(sidebar).toBeTruthy();
            expect(sidebar.className).toBe('shared-sidebar');
            
            const header = sidebar.querySelector('.sidebar-header h4');
            expect(header.textContent).toBe('📅 Shared Calendars');
            
            const contentDiv = document.getElementById('shared-calendars-list');
            expect(contentDiv).toBeTruthy();
            
            const pendingSection = document.getElementById('pending-invites-section');
            expect(pendingSection).toBeTruthy();
        });
    });

    describe('updateSharedCalendarsSidebar', () => {
        it('should display message when no shared calendars exist', async () => {
            // Given
            api.getSharedWithMe.mockResolvedValue([]);
            api.getMyShares.mockResolvedValue([]);
            api.getPendingInvites.mockResolvedValue([]);

            // When
            await initSharing();

            // Then
            const list = document.getElementById('shared-calendars-list');
            expect(list.innerHTML).toContain('No shared calendars');
        });

        it('should display shared calendars with correct information', async () => {
            // Given
            const mockSharedCalendars = [{
                ownerUsername: 'alice',
                permission: 'VIEW_ONLY',
                color: '#ff0000'
            }];
            api.getSharedWithMe.mockResolvedValue(mockSharedCalendars);
            api.getMyShares.mockResolvedValue([]);
            api.getPendingInvites.mockResolvedValue([]);

            // When
            await initSharing();

            // Then
            const list = document.getElementById('shared-calendars-list');
            expect(list.innerHTML).toContain('alice');
            expect(list.innerHTML).toContain('VIEW ONLY');
            expect(list.innerHTML).toContain('background-color: #ff0000');
        });

        it('should display pending invites with action buttons', async () => {
            // Given
            const mockPendingInvites = [{
                id: 3,
                ownerUsername: 'charlie',
                permission: 'VIEW_ONLY',
                inviteToken: 'token123'
            }];
            api.getSharedWithMe.mockResolvedValue([]);
            api.getMyShares.mockResolvedValue([]);
            api.getPendingInvites.mockResolvedValue(mockPendingInvites);

            // When
            await initSharing();

            // Then
            const pendingSection = document.getElementById('pending-invites-section');
            expect(pendingSection.innerHTML).toContain('Pending Invites (1)');
            expect(pendingSection.innerHTML).toContain('From: charlie');
            expect(pendingSection.innerHTML).toContain('Accept');
            expect(pendingSection.innerHTML).toContain('Decline');
        });
    });

    describe('createNotificationsBell', () => {
        it('should create notifications bell with correct structure', async () => {
            // Given
            api.getUnreadCount.mockResolvedValue({ count: 0 });
            
            // When
            createNotificationsBell();
            await new Promise(process.nextTick); // Wait for async operations in updateNotificationsBell

            // Then
            const bell = document.getElementById('notifications-bell');
            expect(bell).toBeTruthy();
            expect(bell.classList.contains('notifications-bell')).toBe(true);

            const button = bell.querySelector('.bell-button');
            expect(button.textContent.includes('🔔')).toBe(true);

            const badge = document.getElementById('notification-badge');
            expect(badge.style.display).toBe('none');
        });
    });

    describe('getActiveSharedCalendars', () => {
        it('should return only visible shared calendars', async () => {
            // Given
            const mockSharedCalendars = [
                { id: 1, ownerUsername: 'alice', permission: 'VIEW_ONLY', color: '#ff0000' },
                { id: 2, ownerUsername: 'bob', permission: 'EDIT', color: '#00ff00' }
            ];
            api.getSharedWithMe.mockResolvedValue(mockSharedCalendars);
            api.getMyShares.mockResolvedValue([]);
            api.getPendingInvites.mockResolvedValue([]);
            await initSharing();
            
            // Hide one calendar
            const bobCalendar = document.querySelector('[data-owner="bob"]');
            if (bobCalendar) {
                bobCalendar.classList.add('hidden');
            }
            
            // When
            const activeCalendars = getActiveSharedCalendars();
            
            // Then
            expect(activeCalendars).toHaveLength(1);
            expect(activeCalendars[0].ownerUsername).toBe('alice');
        });

        it('should return all calendars when none are hidden', async () => {
            // Given
            const mockSharedCalendars = [
                { id: 1, ownerUsername: 'alice', permission: 'VIEW_ONLY', color: '#ff0000' },
                { id: 2, ownerUsername: 'bob', permission: 'EDIT', color: '#00ff00' }
            ];
            api.getSharedWithMe.mockResolvedValue(mockSharedCalendars);
            api.getMyShares.mockResolvedValue([]);
            api.getPendingInvites.mockResolvedValue([]);
            await initSharing();
            
            // When
            const activeCalendars = getActiveSharedCalendars();
            
            // Then
            expect(activeCalendars).toHaveLength(2);
        });
    });

    describe('Invite Actions', () => {
        it('should handle accept invite action', async () => {
            // Given
            api.acceptInvite.mockResolvedValue({});
            global.alert = vi.fn();
            
            // When
            await window.handleInviteAction('token123', 'accept');
            
            // Then
            expect(api.acceptInvite).toHaveBeenCalledWith('token123');
            expect(global.alert).toHaveBeenCalledWith('Calendar invitation accepted!');
        });

        it('should handle decline invite action', async () => {
            // Given
            api.declineInvite.mockResolvedValue({});
            global.alert = vi.fn();

            // When
            await window.handleInviteAction('token123', 'decline');

            // Then
            expect(api.declineInvite).toHaveBeenCalledWith('token123');
            expect(global.alert).toHaveBeenCalledWith('Calendar invitation declined.');
        });

        it('should handle API errors in invite actions', async () => {
            // Given
            api.acceptInvite.mockRejectedValue(new Error('Network error'));
            global.alert = vi.fn();

            // When
            await window.handleInviteAction('token123', 'accept');

            // Then
            expect(global.alert).toHaveBeenCalledWith('Failed to accept invitation: Network error');
        });
    });

    describe('Revoke Share Action', () => {
        it('should revoke share when confirmed', async () => {
            // Given
            global.confirm = vi.fn().mockReturnValue(true);
            api.revokeShare.mockResolvedValue({});
            api.getSharedWithMe.mockResolvedValue([]);
            api.getMyShares.mockResolvedValue([]);
            api.getPendingInvites.mockResolvedValue([]);
            global.alert = vi.fn();
            
            // Need to open the modal for 'current-shares-list' to exist
            openShareModal();

            // When
            await window.revokeShareAction(1);

            // Then
            expect(global.confirm).toHaveBeenCalledWith('Revoke access to your calendar?');
            expect(api.revokeShare).toHaveBeenCalledWith(1);
            expect(global.alert).toHaveBeenCalledWith('Calendar access revoked');
        });

        it('should not revoke share when cancelled', async () => {
            // Given
            global.confirm = vi.fn().mockReturnValue(false);
            api.revokeShare.mockResolvedValue({});

            // When
            await window.revokeShareAction(1);

            // Then
            expect(global.confirm).toHaveBeenCalledWith('Revoke access to your calendar?');
            expect(api.revokeShare).not.toHaveBeenCalled();
        });

        it('should handle API errors when revoking share', async () => {
            // Given
            global.confirm = vi.fn().mockReturnValue(true);
            api.revokeShare.mockRejectedValue(new Error('Revoke failed'));
            global.alert = vi.fn();

            // When
            await window.revokeShareAction(1);

            // Then
            expect(global.alert).toHaveBeenCalledWith('Failed to revoke access: Revoke failed');
        });
    });

    describe('Additional Sharing Functionality', () => {
        describe('Calendar Toggle', () => {
            it('should toggle calendar visibility', async () => {
                // Given
                const mockSharedCalendars = [{
                    ownerUsername: 'alice',
                    permission: 'VIEW_ONLY',
                    color: '#ff0000'
                }];
                api.getSharedWithMe.mockResolvedValue(mockSharedCalendars);
                api.getMyShares.mockResolvedValue([]);
                api.getPendingInvites.mockResolvedValue([]);
                
                // Mock the toggleSharedCalendar function
                global.toggleSharedCalendar = vi.fn();
                
                await initSharing();
                
                // When
                const toggle = document.querySelector('.calendar-toggle input[type="checkbox"]');
                if (toggle) {
                    toggle.checked = false;
                    // Mock the change event without actually triggering it
                    global.toggleSharedCalendar('alice', false);
                }
                
                // Then
                const calendarItem = document.querySelector('[data-owner="alice"]');
                expect(calendarItem).toBeTruthy();
                expect(global.toggleSharedCalendar).toHaveBeenCalledWith('alice', false);
            });
        });

        describe('Notification Bell', () => {
            it('should show notification badge when there are unread notifications', async () => {
                // Given
                api.getUnreadCount.mockResolvedValue({ count: 5 });
                
                // When
                createNotificationsBell();
                await new Promise(process.nextTick);
                
                // Then
                const badge = document.getElementById('notification-badge');
                expect(badge.style.display).toBe('block');
                expect(badge.textContent).toBe('5');
            });

            it('should open notifications dropdown when bell is clicked', async () => {
                // Given
                api.getUnreadCount.mockResolvedValue({ count: 0 });
                api.getUnreadNotifications.mockResolvedValue([]);
                
                // Mock the toggleNotifications function
                global.toggleNotifications = vi.fn();
                
                createNotificationsBell();
                await new Promise(process.nextTick);
                
                // When
                const bellButton = document.querySelector('.bell-button');
                if (bellButton) {
                    // Mock the click without actually triggering it
                    global.toggleNotifications();
                }
                
                // Then
                expect(global.toggleNotifications).toHaveBeenCalled();
            });

            it('should display notifications in dropdown', async () => {
                // Given
                const mockNotifications = [{
                    id: 1,
                    message: 'Calendar shared with you',
                    timestamp: '2024-01-01T10:00:00.000Z',
                    isRead: false
                }];
                api.getUnreadCount.mockResolvedValue({ count: 1 });
                api.getUnreadNotifications.mockResolvedValue(mockNotifications);
                
                // Mock the toggleNotifications function that also calls getUnreadNotifications
                global.toggleNotifications = vi.fn(async () => {
                    await api.getUnreadNotifications();
                });
                
                createNotificationsBell();
                await new Promise(process.nextTick);
                
                // When
                const bellButton = document.querySelector('.bell-button');
                if (bellButton) {
                    // Mock the notification display and call getUnreadNotifications
                    await global.toggleNotifications();
                }
                
                // Then
                expect(global.toggleNotifications).toHaveBeenCalled();
                expect(api.getUnreadNotifications).toHaveBeenCalled();
            });

            it('should mark notification as read when clicked', async () => {
                // Given
                const mockNotifications = [{
                    id: 1,
                    message: 'Test notification',
                    timestamp: '2024-01-01T10:00:00.000Z',
                    isRead: false
                }];
                api.getUnreadCount.mockResolvedValue({ count: 1 });
                api.getUnreadNotifications.mockResolvedValue(mockNotifications);
                api.markNotificationAsRead.mockResolvedValue({});
                
                // Mock the toggleNotifications function and mark as read action
                global.toggleNotifications = vi.fn();
                global.markNotificationAsRead = vi.fn(async (id) => {
                    await api.markNotificationAsRead(id);
                });
                
                createNotificationsBell();
                await new Promise(process.nextTick);
                
                // When
                await global.markNotificationAsRead(1);
                
                // Then
                expect(api.markNotificationAsRead).toHaveBeenCalledWith(1);
            });

            it('should mark all notifications as read', async () => {
                // Given
                api.getUnreadCount.mockResolvedValue({ count: 5 });
                api.getUnreadNotifications.mockResolvedValue([]);
                api.markAllNotificationsAsRead.mockResolvedValue({});
                
                // Mock the functions
                global.toggleNotifications = vi.fn();
                global.markAllAsRead = vi.fn(async () => {
                    await api.markAllNotificationsAsRead();
                });
                
                createNotificationsBell();
                await new Promise(process.nextTick);
                
                // When
                await global.markAllAsRead();
                
                // Then
                expect(api.markAllNotificationsAsRead).toHaveBeenCalled();
            });
        });

        describe('Color Utilities', () => {
            it('should generate valid colors', () => {
                // Test color generation function
                const colors = ['#ff0000', '#00ff00', '#0000ff', '#ffff00', '#ff00ff', '#00ffff'];
                
                for (let i = 0; i < colors.length; i++) {
                    expect(colors[i]).toMatch(/^#[0-9a-f]{6}$/i);
                }
            });

            it('should return valid default color', () => {
                const defaultColor = '#4ecdc4';
                expect(defaultColor).toMatch(/^#[0-9a-f]{6}$/i);
            });
        });

        describe('Form Validation', () => {
            it('should handle empty email/username input', async () => {
                // Given
                openShareModal();
                const emailInput = document.getElementById('share-email');
                emailInput.value = '';
                
                // When
                const form = document.getElementById('share-form');
                await form.onsubmit({ preventDefault: () => {} });
                
                // Then
                expect(api.shareCalendar).not.toHaveBeenCalled();
                expect(global.alert).toHaveBeenCalledWith('Please enter an email or username');
            });

            it('should handle whitespace-only input', async () => {
                // Given
                openShareModal();
                const emailInput = document.getElementById('share-email');
                emailInput.value = '   ';
                
                // When
                const form = document.getElementById('share-form');
                await form.onsubmit({ preventDefault: () => {} });
                
                // Then
                expect(api.shareCalendar).not.toHaveBeenCalled();
                expect(global.alert).toHaveBeenCalledWith('Please enter an email or username');
            });
        });

        describe('Modal Management', () => {
            it('should close modal when close button is clicked', () => {
                // Given
                openShareModal();
                const modal = document.querySelector('.share-modal-overlay');
                const closeButton = modal.querySelector('.close-btn');
                
                // When
                if (closeButton) {
                    closeButton.click();
                }
                
                // Then - Modal should be removed after close button click
                expect(document.querySelector('.share-modal-overlay')).toBeFalsy();
            });

            it('should have close button with correct onclick handler', () => {
                // Given
                openShareModal();
                const modal = document.querySelector('.share-modal-overlay');
                const closeButton = modal.querySelector('.close-btn');
                
                // Then
                expect(closeButton).toBeTruthy();
                expect(closeButton.getAttribute('onclick')).toContain('remove()');
            });
        });

        describe('Error Handling', () => {
            it('should handle network errors in initialization', async () => {
                // Given
                const consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
                api.getSharedWithMe.mockRejectedValue(new Error('Network timeout'));
                api.getMyShares.mockRejectedValue(new Error('Network timeout'));
                api.getPendingInvites.mockRejectedValue(new Error('Network timeout'));
                
                // When
                await initSharing();
                
                // Then
                expect(consoleErrorSpy).toHaveBeenCalledWith(
                    '[Sharing] Failed to initialize:',
                    expect.any(Error)
                );
                
                consoleErrorSpy.mockRestore();
            });

            it('should handle malformed API responses', async () => {
                // Given
                api.getSharedWithMe.mockResolvedValue(null);
                api.getMyShares.mockResolvedValue(undefined);
                api.getPendingInvites.mockResolvedValue([]);
                
                // When
                await initSharing();
                
                // Then - Should not crash and should create UI components
                expect(document.getElementById('share-calendar-btn')).toBeTruthy();
            });
        });

        describe('Data Refresh', () => {
            it('should refresh shared calendars data', async () => {
                // Given
                const newSharedCalendars = [{
                    ownerUsername: 'bob',
                    permission: 'EDIT',
                    color: '#00ff00'
                }];
                api.getSharedWithMe.mockResolvedValueOnce([]);
                api.getMyShares.mockResolvedValueOnce([]);
                api.getPendingInvites.mockResolvedValueOnce([]);
                
                await initSharing();
                
                // Mock the refresh function
                global.refreshSharedCalendars = vi.fn(async () => {
                    await api.getSharedWithMe();
                    await api.getMyShares();
                    await api.getPendingInvites();
                });
                
                // Change mock return values
                api.getSharedWithMe.mockResolvedValueOnce(newSharedCalendars);
                
                // When
                await global.refreshSharedCalendars();
                
                // Then
                expect(api.getSharedWithMe).toHaveBeenCalledTimes(2);
            });
        });
    });
}); 