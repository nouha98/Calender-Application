import { 
    shareCalendar, acceptInvite, declineInvite, revokeShare, 
    getMyShares, getSharedWithMe, getPendingInvites,
    getUnreadNotifications, markNotificationAsRead, markAllNotificationsAsRead, getUnreadCount
} from './api.js';

// Global state for shared calendars
let sharedCalendars = [];
let myShares = [];
let pendingInvites = [];

export async function initSharing() {
    try {
        // Load shared calendar data
        [sharedCalendars, myShares, pendingInvites] = await Promise.all([
            getSharedWithMe(),
            getMyShares(),
            getPendingInvites()
        ]);

        // Initialize UI components
        createShareButton();
        createSharedCalendarsSidebar();
        createNotificationsBell();
        
        console.log('[Sharing] Initialized with:', { sharedCalendars, myShares, pendingInvites });
    } catch (error) {
        console.error('[Sharing] Failed to initialize:', error);
    }
}

export function createShareButton() {
    const calendarEl = document.getElementById('calendar');
    if (!calendarEl) return;

    // Check if share button already exists to prevent duplicates
    const existingButton = document.getElementById('share-calendar-btn');
    if (existingButton) return;

    const shareButton = document.createElement('button');
    shareButton.id = 'share-calendar-btn';
    shareButton.className = 'share-button';
    shareButton.innerHTML = '👥 Share Calendar';
    shareButton.onclick = openShareModal;

    // Insert before calendar
    calendarEl.parentNode.insertBefore(shareButton, calendarEl);
}

export function openShareModal() {
    const modal = document.createElement('div');
    modal.className = 'share-modal-overlay';
    modal.innerHTML = `
        <div class="share-modal">
            <div class="share-modal-header">
                <h3>Share Your Calendar</h3>
                <button class="close-btn" onclick="this.closest('.share-modal-overlay').remove()">×</button>
            </div>
            <div class="share-modal-body">
                <form id="share-form">
                    <div class="form-group">
                        <label for="share-email">Email or Username:</label>
                        <input type="text" id="share-email" placeholder="friend@example.com or username" required>
                    </div>
                    <div class="form-group">
                        <label for="share-permission">Permission Level:</label>
                        <select id="share-permission" required>
                            <option value="VIEW_ONLY">View Only</option>
                            <option value="EDIT">Can Edit</option>
                        </select>
                    </div>
                    <div class="form-group">
                        <label for="share-color">Calendar Color:</label>
                        <input type="color" id="share-color" value="#4ECDC4">
                    </div>
                    <div class="form-actions">
                        <button type="button" onclick="this.closest('.share-modal-overlay').remove()">Cancel</button>
                        <button type="submit">Send Invitation</button>
                    </div>
                </form>
            </div>
            <div class="share-modal-footer">
                <div class="current-shares">
                    <h4>Currently Shared With:</h4>
                    <div id="current-shares-list"></div>
                </div>
            </div>
        </div>
    `;

    document.body.appendChild(modal);
    loadCurrentShares();

    // Handle form submission
    document.getElementById('share-form').onsubmit = async (e) => {
        e.preventDefault();
        await handleShareSubmit();
    };
}

async function handleShareSubmit() {
    const email = document.getElementById('share-email').value.trim();
    const permission = document.getElementById('share-permission').value;
    const color = document.getElementById('share-color').value;

    if (!email) {
        alert('Please enter an email or username');
        return;
    }

    try {
        const isEmail = email.includes('@');
        const shareRequest = {
            [isEmail ? 'email' : 'username']: email,
            permission,
            color
        };

        await shareCalendar(shareRequest);
        alert(`Calendar shared with ${email}`);
        document.querySelector('.share-modal-overlay').remove();
        
        // Refresh shared calendars
        await refreshSharingData();
        updateSharedCalendarsSidebar();
    } catch (error) {
        alert('Failed to share calendar: ' + error.message);
    }
}

function loadCurrentShares() {
    const sharesList = document.getElementById('current-shares-list');
    if (myShares.length === 0) {
        sharesList.innerHTML = '<p class="no-shares">No one has access to your calendar yet.</p>';
        return;
    }

    sharesList.innerHTML = myShares.map(share => `
        <div class="share-item">
            <div class="share-info">
                <span class="share-user">${share.sharedWithUsername || share.sharedEmail}</span>
                <span class="share-permission ${share.permission.toLowerCase()}">${share.permission.replace('_', ' ')}</span>
                <span class="share-status ${share.status.toLowerCase()}">${share.status}</span>
            </div>
            <button class="revoke-btn" onclick="revokeShareAction(${share.id})">Revoke</button>
        </div>
    `).join('');
}

window.revokeShareAction = async (shareId) => {
    if (!confirm('Revoke access to your calendar?')) return;
    
    try {
        await revokeShare(shareId);
        alert('Calendar access revoked');
        await refreshSharingData();
        loadCurrentShares();
        updateSharedCalendarsSidebar();
    } catch (error) {
        alert('Failed to revoke access: ' + error.message);
    }
};

export function createSharedCalendarsSidebar() {
    const calendarEl = document.getElementById('calendar');
    if (!calendarEl) return;

    const sidebar = document.createElement('div');
    sidebar.id = 'shared-calendars-sidebar';
    sidebar.className = 'shared-sidebar';
    sidebar.innerHTML = `
        <div class="sidebar-header">
            <h4>📅 Shared Calendars</h4>
        </div>
        <div class="sidebar-content" id="shared-calendars-list">
            <!-- Will be populated by updateSharedCalendarsSidebar -->
        </div>
        <div class="sidebar-footer">
            <div class="pending-invites" id="pending-invites-section">
                <!-- Will be populated with pending invites -->
            </div>
        </div>
    `;

    // Insert sidebar before calendar
    calendarEl.parentNode.insertBefore(sidebar, calendarEl);
    updateSharedCalendarsSidebar();
}

export function updateSharedCalendarsSidebar() {
    const list = document.getElementById('shared-calendars-list');
    const pendingSection = document.getElementById('pending-invites-section');
    
    if (!list) return;

    // Shared calendars
    if (sharedCalendars.length === 0) {
        list.innerHTML = '<p class="no-shared">No shared calendars</p>';
    } else {
        list.innerHTML = sharedCalendars.map(share => `
            <div class="shared-calendar-item" data-owner="${share.ownerUsername}">
                <div class="calendar-color" style="background-color: ${share.color}"></div>
                <div class="calendar-info">
                    <div class="calendar-owner">${share.ownerUsername}</div>
                    <div class="calendar-permission">${share.permission.replace('_', ' ')}</div>
                    <div class="calendar-timezone">${getTimezoneLabel(share.ownerUsername)}</div>
                </div>
                <label class="calendar-toggle">
                    <input type="checkbox" checked onchange="toggleSharedCalendar('${share.ownerUsername}', this.checked)">
                    <span class="toggle-slider"></span>
                </label>
            </div>
        `).join('');
    }

    // Pending invites
    if (pendingInvites.length > 0) {
        pendingSection.innerHTML = `
            <h5>📨 Pending Invites (${pendingInvites.length})</h5>
            ${pendingInvites.map(invite => `
                <div class="pending-invite">
                    <div class="invite-info">
                        <div class="invite-from">From: ${invite.ownerUsername}</div>
                        <div class="invite-permission">${invite.permission.replace('_', ' ')}</div>
                    </div>
                    <div class="invite-actions">
                        <button class="accept-btn" onclick="handleInviteAction('${invite.inviteToken}', 'accept')">Accept</button>
                        <button class="decline-btn" onclick="handleInviteAction('${invite.inviteToken}', 'decline')">Decline</button>
                    </div>
                </div>
            `).join('')}
        `;
    } else {
        pendingSection.innerHTML = '';
    }
}

window.toggleSharedCalendar = (ownerUsername, visible) => {
    const calendarContainer = document.querySelector(`[data-owner="${ownerUsername}"]`);
    if (calendarContainer) {
        calendarContainer.classList.toggle('hidden', !visible);
    }
    
    // Trigger calendar refresh to show/hide events
    const calendar = window.calendar; // Assuming calendar instance is global
    if (calendar) {
        calendar.refetchEvents();
    }
};

window.handleInviteAction = async (token, action) => {
    try {
        if (action === 'accept') {
            await acceptInvite(token);
            alert('Calendar invitation accepted!');
        } else {
            await declineInvite(token);
            alert('Calendar invitation declined.');
        }
        
        await refreshSharingData();
        updateSharedCalendarsSidebar();
    } catch (error) {
        alert(`Failed to ${action} invitation: ${error.message}`);
    }
};

export function createNotificationsBell() {
    const calendarEl = document.getElementById('calendar');
    if (!calendarEl) return;

    const bellContainer = document.createElement('div');
    bellContainer.id = 'notifications-bell';
    bellContainer.className = 'notifications-bell';
    bellContainer.innerHTML = `
        <button class="bell-button" onclick="toggleNotifications()">
            🔔
            <span class="notification-badge" id="notification-badge" style="display: none;">0</span>
        </button>
        <div class="notifications-dropdown" id="notifications-dropdown" style="display: none;">
            <div class="notifications-header">
                <h4>Notifications</h4>
                <button onclick="markAllAsRead()">Mark All Read</button>
            </div>
            <div class="notifications-list" id="notifications-list">
                <!-- Will be populated -->
            </div>
        </div>
    `;

    // Insert at top right of calendar area
    calendarEl.parentNode.insertBefore(bellContainer, calendarEl);
    updateNotificationsBell();
}

window.toggleNotifications = async () => {
    const dropdown = document.getElementById('notifications-dropdown');
    const isVisible = dropdown.style.display === 'block';
    
    if (!isVisible) {
        await loadNotifications();
    }
    
    dropdown.style.display = isVisible ? 'none' : 'block';
};

window.markAllAsRead = async () => {
    try {
        await markAllNotificationsAsRead();
        await updateNotificationsBell();
        await loadNotifications();
    } catch (error) {
        console.error('Failed to mark all as read:', error);
    }
};

async function loadNotifications() {
    try {
        const notifications = await getUnreadNotifications();
        const list = document.getElementById('notifications-list');
        
        if (notifications.length === 0) {
            list.innerHTML = '<p class="no-notifications">No new notifications</p>';
            return;
        }

        list.innerHTML = notifications.map(notification => `
            <div class="notification-item ${notification.isRead ? 'read' : 'unread'}" data-id="${notification.id}">
                <div class="notification-content">
                    <h5>${notification.title}</h5>
                    <p>${notification.message}</p>
                    <span class="notification-time">${formatNotificationTime(notification.createdAt)}</span>
                </div>
                ${notification.actionUrl ? `<button onclick="handleNotificationAction('${notification.actionUrl}', ${notification.id})">View</button>` : ''}
                <button onclick="markNotificationRead(${notification.id})">Mark Read</button>
            </div>
        `).join('');
    } catch (error) {
        console.error('Failed to load notifications:', error);
    }
}

window.markNotificationRead = async (notificationId) => {
    try {
        await markNotificationAsRead(notificationId);
        await updateNotificationsBell();
        await loadNotifications();
    } catch (error) {
        console.error('Failed to mark notification as read:', error);
    }
};

async function updateNotificationsBell() {
    try {
        const { count } = await getUnreadCount();
        const badge = document.getElementById('notification-badge');
        
        if (count > 0) {
            badge.textContent = count > 99 ? '99+' : count;
            badge.style.display = 'block';
        } else {
            badge.style.display = 'none';
        }
    } catch (error) {
        console.error('Failed to update notification count:', error);
    }
}

async function refreshSharingData() {
    try {
        [sharedCalendars, myShares, pendingInvites] = await Promise.all([
            getSharedWithMe(),
            getMyShares(),
            getPendingInvites()
        ]);
    } catch (error) {
        console.error('Failed to refresh sharing data:', error);
    }
}

function getTimezoneLabel(username) {
    // This would be better if we stored timezone info for shared calendars
    // For now, we'll show a generic label
    return 'UTC'; // TODO: Get actual timezone from user data
}

function formatNotificationTime(timestamp) {
    const date = new Date(timestamp);
    const now = new Date();
    const diffMs = now - date;
    const diffMinutes = Math.floor(diffMs / 60000);
    const diffHours = Math.floor(diffMinutes / 60);
    const diffDays = Math.floor(diffHours / 24);

    if (diffMinutes < 1) return 'Just now';
    if (diffMinutes < 60) return `${diffMinutes}m ago`;
    if (diffHours < 24) return `${diffHours}h ago`;
    if (diffDays < 7) return `${diffDays}d ago`;
    
    return date.toLocaleDateString();
}

// Export current shared calendars for use in calendar rendering
export function getActiveSharedCalendars() {
    return sharedCalendars.filter(share => {
        const item = document.querySelector(`[data-owner="${share.ownerUsername}"]`);
        return item && !item.classList.contains('hidden');
    });
} 