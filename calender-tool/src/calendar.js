import { request, getTags, getToken, getMe, checkAvailability, getSchedulingSuggestions } from './api.js';
import { logout } from './auth.js';
import { initSharing, createShareButton, createSharedCalendarsSidebar, createNotificationsBell, getActiveSharedCalendars } from './sharing.js';
import { formatTimeSlot, calculateSlotDuration } from './time.js';
import { Calendar } from '@fullcalendar/core';
import dayGridPlugin from '@fullcalendar/daygrid';
import timeGridPlugin from '@fullcalendar/timegrid';
import interactionPlugin from '@fullcalendar/interaction';

// Luxon (loaded globally via CDN in calendar.html)
export const { DateTime } = luxon;

// Exported for testing, and used in the DOMContentLoaded listener
export async function initCalendar(api, calEl, openEditorFn) {
  const token = api.getToken();
  if (!token) {
    console.warn('[DEBUG] No token found – redirecting to login');
    if (location) location.href = '/views/login.html';
    return;
  }

  const currentUser = await api.getMe().catch(err => {
    console.error('Failed to load user details', err);
    logout();
    return null;
  });

  if (!currentUser) return;

  try {
    if (currentUser.timezone) {
      localStorage.setItem('tz', currentUser.timezone);
    }
  } catch (e) {
    console.warn('[Timezone] Failed to persist timezone in localStorage', e);
  }

  const userTags = await api.getTags().catch(err => { console.error('Failed to load tags', err); return []; });

  // Initialize sharing functionality
  await initSharing();

  const calendar = new Calendar(calEl, {
    plugins: [dayGridPlugin, timeGridPlugin, interactionPlugin],
    timeZone: currentUser.timezone,
    initialView: 'dayGridMonth',
    headerToolbar: {
      left:   'prev,next today',
      center: 'title',
      right:  'dayGridMonth,timeGridWeek,timeGridDay'
    },
    buttonText: {
      today: 'Today',
      month: 'Month',
      week:  'Week',
      day:   'Day'
    },
    selectable: true,
    events: async (info, success, failure) => {
      try {
        let url = `/events?start=${encodeURIComponent(info.start.toISOString())}&end=${encodeURIComponent(info.end.toISOString())}`;
        const recurrenceFilter = window.currentRecurrenceFilter;
        if (recurrenceFilter && recurrenceFilter !== 'all') {
          url += `&recurrence=${encodeURIComponent(recurrenceFilter)}`;
        }
        const evts = await api.request(url);
        success(
            evts.map(e => {
              const USER_TZ = currentUser.timezone || Intl.DateTimeFormat().resolvedOptions().timeZone;
              const startTimeUTC = e.startTime ? DateTime.fromISO(e.startTime, { zone: 'utc' }) : null;
              const endTimeUTC = e.endTime ? DateTime.fromISO(e.endTime, { zone: 'utc' }) : null;
              const startTimeLocal = startTimeUTC ? startTimeUTC.setZone(USER_TZ) : null;
              const endTimeLocal = endTimeUTC ? endTimeUTC.setZone(USER_TZ) : null;
              
              // Determine event color and styling based on shared calendar info
              let backgroundColor = getRecurrenceColor(e.recurrence) || e.tag?.color;
              let borderColor = backgroundColor;
              let textColor = '#000';
              
              if (e.isFromSharedCalendar && e.sharedCalendarColor) {
                backgroundColor = e.sharedCalendarColor;
                borderColor = e.sharedCalendarColor;
                textColor = '#fff'; // White text for shared calendar events
              }
              
              return {
                id: e.id ?? e.masterId ?? crypto.randomUUID(),
                title: e.title,
                start: startTimeLocal ? startTimeLocal.toISO() : null,
                end: endTimeLocal ? endTimeLocal.toISO() : null,
                backgroundColor: backgroundColor,
                borderColor: borderColor,
                textColor: textColor,
                extendedProps: {
                  recurrence: e.recurrence,
                  tagName: e.tag?.name,
                  shareToken: e.shareToken,
                  location: e.location,
                  description: e.description,
                  isFromSharedCalendar: e.isFromSharedCalendar,
                  ownerUsername: e.ownerUsername,
                  sharedCalendarColor: e.sharedCalendarColor
                }
              };
            })
        );
      } catch (err) {
        console.error("Failed to fetch events:", err);
        failure(err);
      }
    },
    select: info => openEditorFn({ startTime: info.startStr, endTime: info.endStr }, userTags, calendar, api),
    eventClick: async info => {
        const isRecurring = info.event.extendedProps.recurrence && info.event.extendedProps.recurrence !== 'NONE';
        const isFromSharedCalendar = info.event.extendedProps.isFromSharedCalendar;
        
        // Create event actions modal
        const modal = createEventActionsModal(info.event, isFromSharedCalendar, isRecurring, api, calendar, userTags);
        document.body.appendChild(modal);
    },
    eventDidMount: info => {
      // Add recurrence indicator
      if (info.event.extendedProps?.recurrence && info.event.extendedProps.recurrence !== 'NONE') {
        info.el.classList.add('fc-recurring');
        const recurrenceBadge = document.createElement('span');
        const recurrenceIcons = { 'DAILY': '📅', 'WEEKLY': '🔄', 'MONTHLY': '📆' };
        recurrenceBadge.textContent = recurrenceIcons[info.event.extendedProps.recurrence] || '🔁';
        recurrenceBadge.className = 'fc-recurrence-badge';
        recurrenceBadge.title = `Repeats ${info.event.extendedProps.recurrence.toLowerCase()}`;
        const titleEl = info.el.querySelector('.fc-event-title');
        if (titleEl) titleEl.prepend(recurrenceBadge);
      }
      
      // Add tag badge
      if (info.event.extendedProps.tagName) {
        const badge = document.createElement('span');
        badge.textContent = info.event.extendedProps.tagName;
        badge.className = 'fc-tag-badge';
        const titleEl = info.el.querySelector('.fc-event-title');
        if (titleEl) titleEl.prepend(badge);
      }
      
      // Add share indicator
      if (info.event.extendedProps.shareToken) {
        const badgeShare = document.createElement('span');
        badgeShare.textContent = '👥';
        badgeShare.className = 'fc-share-badge';
        const titleEl2 = info.el.querySelector('.fc-event-title');
        if (titleEl2) titleEl2.prepend(badgeShare);
      }
      
      // Add shared calendar indicator
      if (info.event.extendedProps.isFromSharedCalendar) {
        info.el.classList.add('fc-shared-calendar-event');
        const sharedBadge = document.createElement('span');
        sharedBadge.textContent = `📱${info.event.extendedProps.ownerUsername}`;
        sharedBadge.className = 'fc-shared-calendar-badge';
        sharedBadge.title = `From ${info.event.extendedProps.ownerUsername}'s calendar`;
        const titleEl = info.el.querySelector('.fc-event-title');
        if (titleEl) titleEl.prepend(sharedBadge);
      }
      
      // Add location
      if (info.event.extendedProps.location) {
        const locationEl = document.createElement('div');
        locationEl.className = 'fc-event-location';
        locationEl.textContent = '📍 ' + info.event.extendedProps.location;
        info.el.querySelector('.fc-event-title').appendChild(locationEl);
      }
    }
  });

  calendar.render();
  
  // Store calendar globally for sharing integration
  window.calendar = calendar;
  
  createRecurrenceFilter(calendar);
  initReminders(api);

  return calendar; // Return the calendar instance
}

export async function openEditor(data = {}, userTags = [], calendar, api) {
    return new Promise((resolve) => {
        const modal = createEventModal(data, userTags, calendar, api, resolve);
        document.body.appendChild(modal);
        
        // Return the modal immediately for testing
        if (process.env.NODE_ENV === 'test' || typeof global !== 'undefined' && global.vi) {
            return modal;
        }
    });
}
export function showFormError(modal, message) {
        // Remove existing error
        const existingError = modal.querySelector('.form-error');
        if (existingError) existingError.remove();

        const error = document.createElement('div');
        error.className = 'form-error';
        error.textContent = message;
        modal.querySelector('.modal-body').appendChild(error);

        setTimeout(() => error.remove(), 5000);
    }
export function createEventModal(data = {}, userTags = [], calendar, api, resolve) {
    const isEdit = !!data.id;
    const USER_TZ = localStorage.getItem('tz') || Intl.DateTimeFormat().resolvedOptions().timeZone;
    const { DateTime } = luxon;

    // Format times for display
    let displayStartTime = data.startTime;
    let displayEndTime = data.endTime;
    let displayRecurrenceEnd = data.recurrenceEnd;

    if (displayStartTime) {
        displayStartTime = DateTime.fromISO(displayStartTime, { zone: 'utc' }).setZone(USER_TZ).toFormat('yyyy-MM-dd\'T\'HH:mm');
    }
    if (displayEndTime) {
        displayEndTime = DateTime.fromISO(displayEndTime, { zone: 'utc' }).setZone(USER_TZ).toFormat('yyyy-MM-dd\'T\'HH:mm');
    }
    if (displayRecurrenceEnd) {
        displayRecurrenceEnd = DateTime.fromISO(displayRecurrenceEnd, { zone: 'utc' }).setZone(USER_TZ).toFormat('yyyy-MM-dd');
    }

    const startDefault = new Date().toLocaleString('sv-SE', { timeZone: USER_TZ }).replace(' ', 'T');
    const endDefault = new Date(Date.now() + 60 * 60 * 1000).toLocaleString('sv-SE', { timeZone: USER_TZ }).replace(' ', 'T');

    const modal = document.createElement('div');
    modal.className = 'event-modal-overlay';
    modal.innerHTML = `
        <div class="event-modal">
            <div class="modal-header">
                <h3>${isEdit ? '✏️ Edit Event' : '➕ Create New Event'}</h3>
                <button class="close-btn" onclick="this.closest('.event-modal-overlay').remove()">×</button>
            </div>
            <div class="modal-body">
                <form id="event-form">
                    <div class="form-group">
                        <label for="event-title">📝 Event Title</label>
                        <input type="text" id="event-title" name="title" value="${data.title || ''}" required 
                               placeholder="Enter event title">
                    </div>

                    <div class="form-group">
                        <label for="event-description">📋 Description</label>
                        <textarea id="event-description" name="description" rows="3" 
                                  placeholder="Add event description (optional)">${data.description || ''}</textarea>
                    </div>

                    <div class="form-group">
                        <label for="event-location">📍 Location</label>
                        <input type="text" id="event-location" name="location" value="${data.location || ''}" 
                               placeholder="Add location (optional)">
                    </div>

                    <div class="form-row">
                        <div class="form-group">
                            <label for="start-time">🕐 Start Time</label>
                            <input type="datetime-local" id="start-time" name="startTime" 
                                   value="${displayStartTime || startDefault}" required>
                        </div>
                        <div class="form-group">
                            <label for="end-time">🕑 End Time</label>
                            <input type="datetime-local" id="end-time" name="endTime" 
                                   value="${displayEndTime || endDefault}" required>
                        </div>
                    </div>

                    <div class="form-group">
                        <label for="recurrence">🔄 Repeat</label>
                        <select id="recurrence" name="recurrence">
                            <option value="NONE" ${data.recurrence === 'NONE' || !data.recurrence ? 'selected' : ''}>No Repeat</option>
                            <option value="DAILY" ${data.recurrence === 'DAILY' ? 'selected' : ''}>Daily</option>
                            <option value="WEEKLY" ${data.recurrence === 'WEEKLY' ? 'selected' : ''}>Weekly</option>
                            <option value="MONTHLY" ${data.recurrence === 'MONTHLY' ? 'selected' : ''}>Monthly</option>
                        </select>
                    </div>

                    <div class="form-group" id="recurrence-end-group" style="display: ${data.recurrence && data.recurrence !== 'NONE' ? 'block' : 'none'}">
                        <label for="recurrence-end">📅 Repeat Until (Optional)</label>
                        <input type="date" id="recurrence-end" name="recurrenceEnd" value="${displayRecurrenceEnd || ''}">
                    </div>

                    ${userTags.length > 0 ? `
                    <div class="form-group">
                        <label for="event-tag">🏷️ Tag</label>
                        <select id="event-tag" name="tagId">
                            <option value="">No Tag</option>
                            ${userTags.map(tag => `
                                <option value="${tag.id}" ${data.tag?.id == tag.id ? 'selected' : ''} 
                                        style="color: ${tag.color}">
                                    ${tag.name}
                                </option>
                            `).join('')}
                        </select>
                    </div>
                    ` : ''}

                    <div class="timezone-info">
                        <small>🌍 Times are in your timezone: ${USER_TZ}</small>
                    </div>
                </form>
            </div>
            <div class="modal-footer">
                <button type="button" class="btn-secondary" onclick="this.closest('.event-modal-overlay').remove()">
                    Cancel
                </button>
                <button type="button" class="btn-primary" id="save-event-btn">
                    ${isEdit ? 'Update Event' : 'Create Event'}
                </button>
            </div>
        </div>
    `;

    // Add event listeners
    const form = modal.querySelector('#event-form');
    const recurrenceSelect = modal.querySelector('#recurrence');
    const recurrenceEndGroup = modal.querySelector('#recurrence-end-group');
    const saveBtn = modal.querySelector('#save-event-btn');

    // Show/hide recurrence end based on selection
    recurrenceSelect.addEventListener('change', (e) => {
        recurrenceEndGroup.style.display = e.target.value === 'NONE' ? 'none' : 'block';
    });

    // Handle form submission
    saveBtn.addEventListener('click', async () => {
        const formData = new FormData(form);
        
        // Validation
        const title = formData.get('title').trim();
        if (!title) {
            showFormError(modal, 'Please enter an event title');
            return;
        }

        const startTimeStr = formData.get('startTime');
        const endTimeStr = formData.get('endTime');
        
        if (!startTimeStr || !endTimeStr) {
            showFormError(modal, 'Please enter both start and end times');
            return;
        }

        const startDT = DateTime.fromISO(startTimeStr, { zone: USER_TZ });
        const endDT = DateTime.fromISO(endTimeStr, { zone: USER_TZ });
        
        if (!startDT.isValid || !endDT.isValid) {
            showFormError(modal, 'Invalid date/time format');
            return;
        }

        if (startDT >= endDT) {
            showFormError(modal, 'Start time must be before end time');
            return;
        }

        // Prepare data
        const recurrenceEndStr = formData.get('recurrenceEnd');
        const recurrenceEndDT = recurrenceEndStr ? DateTime.fromISO(recurrenceEndStr, { zone: USER_TZ }) : null;
        
        if (recurrenceEndDT && !recurrenceEndDT.isValid) {
            showFormError(modal, 'Invalid recurrence end date');
            return;
        }

        const body = {
            title,
            description: formData.get('description').trim() || null,
            location: formData.get('location').trim() || null,
            startTime: startDT.toUTC().toISO(),
            endTime: endDT.toUTC().toISO(),
            recurrence: formData.get('recurrence'),
            recurrenceEnd: recurrenceEndDT ? recurrenceEndDT.toUTC().toISO() : null
        };

        try {
            saveBtn.disabled = true;
            saveBtn.textContent = 'Saving...';

            if (data.id) {
                let url = `/events/${data.id}?scope=${data.scope ?? 'single'}`;
                if (data.scope === 'single' && data.originalStartTime) {
                    url += `&originalDate=${encodeURIComponent(data.originalStartTime)}`;
                }
                await api.request(url, { method: 'PUT', body });
            } else {
                const tagId = formData.get('tagId');
                const url = tagId ? `/events?tagId=${encodeURIComponent(tagId)}` : '/events';
                await api.request(url, { method: 'POST', body });
            }
            
            if (calendar && calendar.refetchEvents) {
                calendar.refetchEvents();
            }
            modal.remove();
            showSuccessMessage(isEdit ? 'Event updated successfully!' : 'Event created successfully!');
            
            // Resolve the promise for tests
            if (resolve) resolve();
        } catch (err) {
            saveBtn.disabled = false;
            saveBtn.textContent = isEdit ? 'Update Event' : 'Create Event';
            showFormError(modal, 'Error: ' + err.message);
        }
    });

    

    function showSuccessMessage(message) {
        const toast = document.createElement('div');
        toast.className = 'success-toast';
        toast.textContent = message;
        document.body.appendChild(toast);
        
        setTimeout(() => {
            toast.classList.add('show');
        }, 100);
        
        setTimeout(() => {
            toast.remove();
        }, 3000);
    }

    return modal;
}

export function getRecurrenceColor(recurrence) {
    const recurrenceColors = {
        'NONE': null,
        'DAILY': '#e74c3c',
        'WEEKLY': '#f39c12',
        'MONTHLY': '#27ae60'
    };
    return recurrenceColors[recurrence] || null;
}

export function createRecurrenceFilter(calendar) {
    const calendarEl = document.getElementById('calendar');
    if (!calendarEl) return;

    // Check if filter already exists to prevent duplicates
    const existingFilter = document.querySelector('.recurrence-filter-container');
    if (existingFilter) return existingFilter;

    const filterContainer = document.createElement('div');
    filterContainer.className = 'recurrence-filter-container';
    filterContainer.innerHTML = `
      <div class="filter-group">
        <label for="recurrence-filter">Filter by Recurrence:</label>
        <select id="recurrence-filter" class="recurrence-filter-select">
          <option value="all">All Events</option>
          <option value="NONE">One-time Events</option>
          <option value="DAILY">Daily Events</option>
          <option value="WEEKLY">Weekly Events</option>
          <option value="MONTHLY">Monthly Events</option>
          <option value="recurring">All Recurring Events</option>
        </select>
      </div>
    `;

    calendarEl.parentNode.insertBefore(filterContainer, calendarEl);

    document.getElementById('recurrence-filter').addEventListener('change', (e) => {
        window.currentRecurrenceFilter = e.target.value;
        calendar.refetchEvents();
    });
    return filterContainer
}

export function initReminders(api) {
    if (!('Notification' in window)) {
        console.warn('[Reminders] Browser does not support notifications');
        return;
    }

    if (Notification.permission === 'default') {
        Notification.requestPermission().then(status => {
            if (status === 'granted') {
                console.log('[Reminders] Permission granted');
                startReminderLoop(api);
            } else if (status === 'denied') {
                console.warn('[Reminders] Permission denied by user');
                alert('You have blocked notifications. Enable them in your browser settings to receive event reminders.');
            }
        });
    } else if (Notification.permission === 'granted') {
        startReminderLoop(api);
    } else {
        console.warn('[Reminders] Notifications blocked; skipping reminder setup');
        alert('Notifications are currently blocked. To receive event reminders, please enable them in your browser settings.');
    }
}
export function showNotification(evt) {
        const start = new Date(evt.startTime);
        const timeStr = start.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
        new Notification(evt.title, {
            body: `${timeStr}${evt.description ? ' – ' + evt.description : ''}`,
            tag: `event-${evt.id}`
        });
    }
export function startReminderLoop(api) {
    const CHECK_EVERY_MS = 60_000;
    const REMIND_BEFORE_MIN = 10;
    const notified = new Set();

    async function checkUpcoming() {
        const now = new Date();
        const windowEnd = new Date(now.getTime() + REMIND_BEFORE_MIN * 60 * 1000);

        try {
            const upcoming = await api.request(
                `/events?start=${encodeURIComponent(now.toISOString())}&end=${encodeURIComponent(windowEnd.toISOString())}`
            );

            if (Array.isArray(upcoming)) {
                upcoming.forEach(evt => {
                    if (notified.has(evt.id)) return;
                    const startTime = new Date(evt.startTime);
                    const minutesUntilStart = (startTime - now) / 60000;
                    if (minutesUntilStart >= 0 && minutesUntilStart <= REMIND_BEFORE_MIN) {
                        showNotification(evt);
                        notified.add(evt.id);
                    }
                });
            }
        } catch (err) {
            console.error('[Reminders] Failed to fetch upcoming events:', err);
        }
    }

    

    checkUpcoming();
    setInterval(checkUpcoming, CHECK_EVERY_MS);
}

export async function openSmartSchedulingModal(api, calendar) {
    const modal = document.createElement('div');
    modal.className = 'smart-scheduling-modal-overlay';
    modal.innerHTML = `
        <div class="smart-scheduling-modal">
            <div class="modal-header">
                <h3>🤖 Smart Scheduling Assistant</h3>
                <button class="close-btn" onclick="this.closest('.smart-scheduling-modal-overlay').remove()">×</button>
            </div>
            <div class="modal-body">
                <div class="scheduling-form">
                    <div class="form-group">
                        <label for="event-title">Event Title:</label>
                        <input type="text" id="event-title" placeholder="Team Meeting" required>
                    </div>
                    <div class="form-row">
                        <div class="form-group">
                            <label for="start-date">Start Date:</label>
                            <input type="date" id="start-date" required>
                        </div>
                        <div class="form-group">
                            <label for="end-date">End Date:</label>
                            <input type="date" id="end-date" required>
                        </div>
                    </div>
                    <div class="form-group">
                        <label for="duration">Duration (minutes):</label>
                        <input type="number" id="duration" value="60" min="15" max="480" step="15" required>
                    </div>
                    <div class="form-group">
                        <label for="participants">Participants (usernames, comma-separated):</label>
                        <input type="text" id="participants" placeholder="alice, bob, charlie" required>
                    </div>
                    <div class="form-actions">
                        <button type="button" id="check-availability-btn" class="primary-btn">
                            🔍 Check Availability
                        </button>
                        <button type="button" id="get-suggestions-btn" class="secondary-btn">
                            💡 Get Smart Suggestions
                        </button>
                    </div>
                </div>
                <div id="availability-results" class="availability-results" style="display: none;">
                    <h4>📊 Availability Overview</h4>
                    <div id="availability-grid"></div>
                </div>
                <div id="suggestions-results" class="suggestions-results" style="display: none;">
                    <h4>🎯 Smart Scheduling Suggestions</h4>
                    <div id="suggestions-list"></div>
                </div>
            </div>
        </div>
    `;

    document.body.appendChild(modal);

    // Set default dates (today and tomorrow)
    const today = new Date().toISOString().split('T')[0];
    const tomorrow = new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString().split('T')[0];
    document.getElementById('start-date').value = today;
    document.getElementById('end-date').value = tomorrow;

    // Add event listeners
    document.getElementById('check-availability-btn').onclick = () => checkAvailabilityAction(api, calendar);
    document.getElementById('get-suggestions-btn').onclick = () => getSmartSuggestionsAction(api, calendar);
}

async function checkAvailabilityAction(api, calendar) {
    const request = getAvailabilityRequest();
    if (!request) return;

    try {
        const availabilities = await api.checkAvailability(request);
        displayAvailabilityResults(availabilities);
    } catch (error) {
        alert('Failed to check availability: ' + error.message);
    }
}

async function getSmartSuggestionsAction(api, calendar) {
    const request = getAvailabilityRequest();
    if (!request) return;

    try {
        const suggestions = await api.getSchedulingSuggestions(request);
        displaySuggestionsResults(suggestions, calendar);
    } catch (error) {
        alert('Failed to get suggestions: ' + error.message);
    }
}

function getAvailabilityRequest() {
    const title = document.getElementById('event-title').value.trim();
    const startDate = document.getElementById('start-date').value;
    const endDate = document.getElementById('end-date').value;
    const duration = parseInt(document.getElementById('duration').value);
    const participantsStr = document.getElementById('participants').value.trim();

    if (!title || !startDate || !endDate || !duration || !participantsStr) {
        alert('Please fill in all fields');
        return null;
    }

    const participants = participantsStr.split(',').map(p => p.trim()).filter(p => p);
    if (participants.length === 0) {
        alert('Please enter at least one participant');
        return null;
    }

    const startTime = new Date(startDate + 'T00:00:00').toISOString();
    const endTime = new Date(endDate + 'T23:59:59').toISOString();

    return {
        startTime,
        endTime,
        usernames: participants,
        durationMinutes: duration
    };
}

function displayAvailabilityResults(availabilities) {
    const resultsDiv = document.getElementById('availability-results');
    const gridDiv = document.getElementById('availability-grid');
    
    resultsDiv.style.display = 'block';
    
    gridDiv.innerHTML = availabilities.map(availability => `
        <div class="availability-card">
            <div class="user-header">
                <h5>👤 ${availability.username}</h5>
                <span class="timezone-badge">${availability.timezone || 'UTC'}</span>
            </div>
            <div class="time-slots">
                <div class="busy-slots">
                    <h6>🔴 Busy Times</h6>
                    ${availability.busySlots.length === 0 ? 
                        '<p class="no-slots">No busy times found</p>' :
                        availability.busySlots.map(slot => `
                            <div class="time-slot busy">
                                <span class="time">${formatTimeSlot(slot)}</span>
                                <span class="event-title">${slot.eventTitle || 'Busy'}</span>
                            </div>
                        `).join('')
                    }
                </div>
                <div class="available-slots">
                    <h6>🟢 Available Times</h6>
                    ${availability.availableSlots.length === 0 ? 
                        '<p class="no-slots">No available times found</p>' :
                        availability.availableSlots.slice(0, 5).map(slot => `
                            <div class="time-slot available">
                                <span class="time">${formatTimeSlot(slot)}</span>
                                <span class="duration">${calculateSlotDuration(slot)} mins</span>
                            </div>
                        `).join('')
                    }
                </div>
            </div>
        </div>
    `).join('');
}

function displaySuggestionsResults(suggestions, calendar) {
    const resultsDiv = document.getElementById('suggestions-results');
    const listDiv = document.getElementById('suggestions-list');
    
    resultsDiv.style.display = 'block';
    
    if (suggestions.length === 0) {
        listDiv.innerHTML = '<p class="no-suggestions">No suitable time slots found. Try adjusting the date range or duration.</p>';
        return;
    }
    
    listDiv.innerHTML = suggestions.map((suggestion, index) => `
        <div class="suggestion-card">
            <div class="suggestion-header">
                <h5>💡 Suggestion ${index + 1}</h5>
                <span class="suggested-time">${formatTimeSlot(suggestion)}</span>
            </div>
            <div class="participants-info">
                ${suggestion.participants.map(participant => `
                    <div class="participant">
                        <span class="participant-name">👤 ${participant.username}</span>
                        <span class="local-time">${participant.localTime}</span>
                        <span class="availability-status ${participant.isAvailable ? 'available' : 'busy'}">
                            ${participant.isAvailable ? '✅' : '❌'}
                        </span>
                    </div>
                `).join('')}
            </div>
            <div class="suggestion-actions">
                <button class="create-event-btn" onclick="createEventFromSuggestion(${JSON.stringify(suggestion).replace(/"/g, '&quot;')})">
                    📅 Create Event
                </button>
            </div>
        </div>
    `).join('');
}

window.createEventFromSuggestion = async (suggestion) => {
    const title = document.getElementById('event-title')?.value?.trim();
    if (!title) {
        alert('Please enter an event title first.');
        return;
    }

    const eventData = {
        title,
        startTime: suggestion.suggestedStart,
        endTime: suggestion.suggestedEnd,
        description: `Smart scheduled meeting with: ${suggestion.participants.map(p => p.username).join(', ')}`
    };

    try {
        await request('/events', { method: 'POST', body: eventData });
        showSuccessToast('Event created successfully from suggestion!');
        if (window.calendar) {
            window.calendar.refetchEvents();
        }
        const modal = document.querySelector('.smart-scheduling-modal-overlay');
        if (modal) {
            modal.remove();
        }
    } catch (err) {
        showErrorToast('Failed to create event: ' + err.message);
    }
};

// Export functions for testing
export { formatTimeSlot, calculateSlotDuration };

export function createEventActionsModal(event, isFromSharedCalendar, isRecurring, api, calendar, userTags) {
    const modal = document.createElement('div');
    modal.className = 'event-actions-modal-overlay';
    modal.innerHTML = `
        <div class="event-actions-modal">
            <div class="modal-header">
                <h3>📅 ${event.title}</h3>
                <button class="close-btn" onclick="this.closest('.event-actions-modal-overlay').remove()">×</button>
            </div>
            <div class="modal-body">
                <div class="event-details">
                    ${event.extendedProps.description ? `<p class="event-description">📋 ${event.extendedProps.description}</p>` : ''}
                    ${event.extendedProps.location ? `<p class="event-location">📍 ${event.extendedProps.location}</p>` : ''}
                    <p class="event-time">🕐 ${new Date(event.start).toLocaleString()} - ${new Date(event.end).toLocaleString()}</p>
                    ${isFromSharedCalendar ? `<p class="shared-info">👥 From ${event.extendedProps.ownerUsername}'s calendar</p>` : ''}
                    ${event.extendedProps.tagName ? `<p class="event-tag">🏷️ ${event.extendedProps.tagName}</p>` : ''}
                </div>
                
                <div class="action-buttons">
                    ${!isFromSharedCalendar ? `
                        <button class="action-btn edit-btn" id="edit-event-btn">
                            ✏️ Edit Event
                        </button>
                        <button class="action-btn delete-btn" id="delete-event-btn">
                            🗑️ Delete Event
                        </button>
                    ` : ''}
                    
                    <button class="action-btn share-btn" id="share-event-btn">
                        🔗 Share Event
                    </button>
                    
                    <button class="action-btn schedule-btn" id="smart-schedule-btn">
                        🤖 Smart Scheduling
                    </button>
                </div>
            </div>
        </div>
    `;

    // Add event listeners
    const editBtn = modal.querySelector('#edit-event-btn');
    const deleteBtn = modal.querySelector('#delete-event-btn');
    const shareBtn = modal.querySelector('#share-event-btn');
    const scheduleBtn = modal.querySelector('#smart-schedule-btn');

    if (editBtn) {
        editBtn.addEventListener('click', () => {
            modal.remove();
            handleEditEvent(event, isRecurring, userTags, calendar, api);
        });
    }

    if (deleteBtn) {
        deleteBtn.addEventListener('click', () => {
            modal.remove();
            handleDeleteEvent(event, isRecurring, api, calendar);
        });
    }

    shareBtn.addEventListener('click', () => {
        modal.remove();
        openEventShareModal(event, api);
    });

    scheduleBtn.addEventListener('click', () => {
        modal.remove();
        openSmartSchedulingModal(api, calendar);
    });

    return modal;
}

export async function handleEditEvent(event, isRecurring, userTags, calendar, api) {
    let scope = 'single';
    if (isRecurring) {
        const scopeModal = createScopeSelectionModal('edit');
        document.body.appendChild(scopeModal);
        
        scope = await new Promise((resolve) => {
            scopeModal.querySelector('#scope-single').onclick = () => {
                scopeModal.remove();
                resolve('single');
            };
            scopeModal.querySelector('#scope-future').onclick = () => {
                scopeModal.remove();
                resolve('future');
            };
            scopeModal.querySelector('.close-btn').onclick = () => {
                scopeModal.remove();
                resolve(null);
            };
        });
        
        if (!scope) return;
    }

    const eventData = {
        id: event.id,
        title: event.title,
        description: event.extendedProps.description,
        location: event.extendedProps.location,
        startTime: event.startStr,
        endTime: event.endStr,
        recurrence: event.extendedProps.recurrence,
        tag: event.extendedProps.tagName ? { 
            id: event.extendedProps.tagId, 
            name: event.extendedProps.tagName 
        } : null,
        scope,
        originalStartTime: event.startStr
    };

    await openEditor(eventData, userTags, calendar, api);
}

export async function handleDeleteEvent(event, isRecurring, api, calendar) {
    let scope = 'single';
    if (isRecurring) {
        const scopeModal = createScopeSelectionModal('delete');
        document.body.appendChild(scopeModal);
        
        scope = await new Promise((resolve) => {
            scopeModal.querySelector('#scope-single').onclick = () => {
                scopeModal.remove();
                resolve('single');
            };
            scopeModal.querySelector('#scope-future').onclick = () => {
                scopeModal.remove();
                resolve('future');
            };
            scopeModal.querySelector('.close-btn').onclick = () => {
                scopeModal.remove();
                resolve(null);
            };
        });
        
        if (!scope) return;
    }

    const confirmed = await showConfirmDialog(
        'Confirm Deletion',
        `Are you sure you want to delete "${event.title}"?${isRecurring ? ` This will ${scope === 'future' ? 'delete this and all future occurrences' : 'delete only this occurrence'}.` : ''}`
    );

    if (!confirmed) return;

    try {
        const url = isRecurring
            ? `/events/${event.id}?scope=${scope}&date=${encodeURIComponent(event.startStr)}`
            : `/events/${event.id}`;
        
        await api.request(url, { method: 'DELETE' });
        calendar.refetchEvents();
        showSuccessToast('Event deleted successfully!');
    } catch (err) {
        showErrorToast('Failed to delete event: ' + err.message);
    }
}

export function createScopeSelectionModal(action) {
    const modal = document.createElement('div');
    modal.className = 'scope-modal-overlay';
    modal.innerHTML = `
        <div class="scope-modal">
            <div class="modal-header">
                <h3>🔄 Recurring Event Options</h3>
                <button class="close-btn">×</button>
            </div>
            <div class="modal-body">
                <p>This is a recurring event. What would you like to ${action}?</p>
                <div class="scope-buttons">
                    <button class="scope-btn" id="scope-single">
                        📅 Only this event
                    </button>
                    <button class="scope-btn" id="scope-future">
                        🔄 This and all future events
                    </button>
                </div>
            </div>
        </div>
    `;
    return modal;
}

export function openEventShareModal(event, api) {
    const modal = document.createElement('div');
    modal.className = 'event-share-modal-overlay';
    modal.innerHTML = `
        <div class="event-share-modal">
            <div class="modal-header">
                <h3>🔗 Share Event</h3>
                <button class="close-btn" onclick="this.closest('.event-share-modal-overlay').remove()">×</button>
            </div>
            <div class="modal-body">
                <div class="share-option">
                    <h4>📎 Share Link</h4>
                    <p>Generate a public link for this event</p>
                    <button class="share-action-btn" id="generate-link-btn">
                        Generate Share Link
                    </button>
                </div>
                
                <div class="share-divider"></div>
                
                <div class="share-option">
                    <h4>👥 Invite Collaborator</h4>
                    <p>Add someone as a collaborator to this event</p>
                    <div class="invite-form">
                        <input type="text" id="invite-username" placeholder="Enter username" required>
                        <select id="invite-role">
                            <option value="VIEWER">Viewer</option>
                            <option value="EDITOR">Editor</option>
                        </select>
                        <button class="share-action-btn" id="invite-user-btn">
                            Send Invitation
                        </button>
                    </div>
                </div>
            </div>
        </div>
    `;

    document.body.appendChild(modal);

    // Add event listeners
    const generateLinkBtn = modal.querySelector('#generate-link-btn');
    const inviteBtn = modal.querySelector('#invite-user-btn');

    generateLinkBtn.addEventListener('click', async () => {
        try {
            generateLinkBtn.disabled = true;
            generateLinkBtn.textContent = 'Generating...';
            
            const link = await api.request(`/events/${event.id}/share`, { method: 'POST' });
            await navigator.clipboard.writeText(link);
            
            showSuccessToast('Share link copied to clipboard!');
            modal.remove();
        } catch (err) {
            showErrorToast('Failed to generate share link: ' + err.message);
        } finally {
            generateLinkBtn.disabled = false;
            generateLinkBtn.textContent = 'Generate Share Link';
        }
    });

    inviteBtn.addEventListener('click', async () => {
        const username = modal.querySelector('#invite-username').value.trim();
        const role = modal.querySelector('#invite-role').value;

        if (!username) {
            showFormError(modal, 'Please enter a username');
            return;
        }

        try {
            inviteBtn.disabled = true;
            inviteBtn.textContent = 'Sending...';
            
            await api.request(`/events/${event.id}/invite`, { 
                method: 'POST', 
                body: { username, role } 
            });
            
            showSuccessToast('Invitation sent successfully!');
            modal.remove();
        } catch (err) {
            showFormError(modal, 'Failed to send invitation: ' + err.message);
        } finally {
            inviteBtn.disabled = false;
            inviteBtn.textContent = 'Send Invitation';
        }
    });
        return modal;

}

function showConfirmDialog(title, message) {
    return new Promise((resolve) => {
        const modal = document.createElement('div');
        modal.className = 'confirm-modal-overlay';
        modal.innerHTML = `
            <div class="confirm-modal">
                <div class="modal-header">
                    <h3>${title}</h3>
                </div>
                <div class="modal-body">
                    <p>${message}</p>
                </div>
                <div class="modal-footer">
                    <button class="btn-secondary" id="cancel-btn">Cancel</button>
                    <button class="btn-danger" id="confirm-btn">Confirm</button>
                </div>
            </div>
        `;

        document.body.appendChild(modal);

        modal.querySelector('#confirm-btn').onclick = () => {
            modal.remove();
            resolve(true);
        };

        modal.querySelector('#cancel-btn').onclick = () => {
            modal.remove();
            resolve(false);
        };
    });
}

export function showSuccessToast(message) {
    const toast = document.createElement('div');
    toast.className = 'success-toast show';
    toast.textContent = message;
    document.body.appendChild(toast);
    
    setTimeout(() => toast.remove(), 3000);
}

export function showErrorToast(message) {
    const toast = document.createElement('div');
    toast.className = 'error-toast show';
    toast.textContent = message;
    document.body.appendChild(toast);
    
    setTimeout(() => toast.remove(), 5000);
}


document.addEventListener('DOMContentLoaded', () => {
    const api = { request, getTags, getToken, getMe, checkAvailability, getSchedulingSuggestions };
    const calEl = document.getElementById('calendar');
    if (calEl) {
        initCalendar(api, calEl, openEditor);
    }
    const logoutBtn = document.getElementById('logout-btn');
    if(logoutBtn) {
        logoutBtn.addEventListener('click', logout);
    }
});

const style = document.createElement('style');
style.textContent = `
    .fc-event-location {
        font-size: 0.85em;
        margin-top: 2px;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: normal;
        max-height: 2.4em;
        line-height: 1.2;
    }
    
    .recurrence-filter-container {
        margin-bottom: 16px;
        padding: 12px;
        background: #f8f9fa;
        border-radius: 6px;
        border: 1px solid #e9ecef;
    }
    
    .filter-group {
        display: flex;
        align-items: center;
        gap: 12px;
    }
    
    .filter-group label {
        font-weight: 500;
        color: #495057;
        margin: 0;
    }
    
    .recurrence-filter-select {
        padding: 6px 12px;
        border: 1px solid #ced4da;
        border-radius: 4px;
        background: white;
        color: #495057;
        font-size: 14px;
        min-width: 160px;
    }
    
    .recurrence-filter-select:focus {
        outline: none;
        border-color: #80bdff;
        box-shadow: 0 0 0 0.2rem rgba(0,123,255,.25);
    }
    
    .fc-recurrence-badge {
        background: rgba(0,0,0,0.1);
        color: #333;
        padding: 1px 4px;
        border-radius: 3px;
        font-size: 0.75em;
        margin-right: 4px;
        cursor: help;
    }
    
    .fc-recurring {
        border-left: 4px solid #007bff !important;
    }

    .fc-shared-calendar-event {
        border-left: 4px solid #28a745 !important;
        opacity: 0.9;
    }

    .fc-shared-calendar-badge {
        background: rgba(40, 167, 69, 0.8);
        color: white;
        padding: 1px 4px;
        border-radius: 3px;
        font-size: 0.7em;
        margin-right: 4px;
        font-weight: bold;
    }

    .fc-tag-badge {
        background: rgba(255, 193, 7, 0.8);
        color: #212529;
        padding: 1px 4px;
        border-radius: 3px;
        font-size: 0.7em;
        margin-right: 4px;
    }

    .fc-share-badge {
        background: rgba(220, 53, 69, 0.8);
        color: white;
        padding: 1px 4px;
        border-radius: 3px;
        font-size: 0.7em;
        margin-right: 4px;
    }

    /* Sharing Components */
    .share-button {
        background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
        color: white;
        border: none;
        padding: 12px 24px;
        border-radius: 8px;
        font-size: 14px;
        font-weight: 600;
        cursor: pointer;
        margin-bottom: 16px;
        transition: all 0.3s ease;
        box-shadow: 0 4px 6px rgba(0, 0, 0, 0.1);
    }

    .share-button:hover {
        transform: translateY(-2px);
        box-shadow: 0 6px 12px rgba(0, 0, 0, 0.15);
    }

    .shared-sidebar {
        background: white;
        border: 1px solid #e9ecef;
        border-radius: 12px;
        padding: 20px;
        margin-bottom: 20px;
        box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
    }

    .sidebar-header h4 {
        margin: 0 0 16px 0;
        color: #495057;
        font-size: 18px;
        font-weight: 600;
    }

    .shared-calendar-item {
        display: flex;
        align-items: center;
        padding: 12px;
        border: 1px solid #dee2e6;
        border-radius: 8px;
        margin-bottom: 8px;
        transition: all 0.2s ease;
    }

    .shared-calendar-item:hover {
        border-color: #adb5bd;
        background: #f8f9fa;
    }

    .calendar-color {
        width: 16px;
        height: 16px;
        border-radius: 50%;
        margin-right: 12px;
        border: 2px solid #fff;
        box-shadow: 0 0 0 1px rgba(0, 0, 0, 0.1);
    }

    .calendar-info {
        flex: 1;
    }

    .calendar-owner {
        font-weight: 600;
        color: #495057;
        font-size: 14px;
    }

    .calendar-permission {
        font-size: 12px;
        color: #6c757d;
        text-transform: capitalize;
    }

    .calendar-timezone {
        font-size: 11px;
        color: #868e96;
        background: #e9ecef;
        padding: 2px 6px;
        border-radius: 10px;
        display: inline-block;
        margin-top: 4px;
    }

    .calendar-toggle {
        position: relative;
        display: inline-block;
        width: 48px;
        height: 24px;
    }

    .calendar-toggle input {
        opacity: 0;
        width: 0;
        height: 0;
    }

    .toggle-slider {
        position: absolute;
        cursor: pointer;
        top: 0;
        left: 0;
        right: 0;
        bottom: 0;
        background-color: #ccc;
        transition: .4s;
        border-radius: 24px;
    }

    .toggle-slider:before {
        position: absolute;
        content: "";
        height: 18px;
        width: 18px;
        left: 3px;
        bottom: 3px;
        background-color: white;
        transition: .4s;
        border-radius: 50%;
    }

    input:checked + .toggle-slider {
        background-color: #28a745;
    }

    input:checked + .toggle-slider:before {
        transform: translateX(24px);
    }

    .pending-invite {
        background: #fff3cd;
        border: 1px solid #ffeaa7;
        border-radius: 8px;
        padding: 12px;
        margin-bottom: 8px;
    }

    .invite-actions {
        display: flex;
        gap: 8px;
        margin-top: 8px;
    }

    .accept-btn, .decline-btn {
        padding: 6px 12px;
        border: none;
        border-radius: 4px;
        font-size: 12px;
        cursor: pointer;
        font-weight: 500;
    }

    .accept-btn {
        background: #28a745;
        color: white;
    }

    .decline-btn {
        background: #dc3545;
        color: white;
    }

    /* Modal Styles */
    .share-modal-overlay, .smart-scheduling-modal-overlay, .event-actions-modal-overlay, .scope-modal-overlay, .event-share-modal-overlay, .confirm-modal-overlay {
        position: fixed;
        top: 0;
        left: 0;
        right: 0;
        bottom: 0;
        background: rgba(0, 0, 0, 0.6);
        display: flex;
        align-items: center;
        justify-content: center;
        z-index: 1000;
        backdrop-filter: blur(4px);
    }

    .share-modal, .smart-scheduling-modal, .event-actions-modal, .scope-modal, .event-share-modal, .confirm-modal {
        background: white;
        border-radius: 16px;
        padding: 0;
        width: 90%;
        max-width: 600px;
        max-height: 90vh;
        overflow-y: auto;
        box-shadow: 0 20px 60px rgba(0, 0, 0, 0.2);
        animation: modalSlideIn 0.3s ease-out;
    }

    @keyframes modalSlideIn {
        from {
            opacity: 0;
            transform: translateY(-50px) scale(0.95);
        }
        to {
            opacity: 1;
            transform: translateY(0) scale(1);
        }
    }

    .modal-header {
        padding: 24px 24px 16px 24px;
        border-bottom: 1px solid #e9ecef;
        display: flex;
        align-items: center;
        justify-content: space-between;
    }

    .modal-header h3 {
        margin: 0;
        color: #495057;
        font-size: 20px;
        font-weight: 600;
    }

    .close-btn {
        background: none;
        border: none;
        font-size: 24px;
        cursor: pointer;
        color: #6c757d;
        padding: 0;
        width: 32px;
        height: 32px;
        border-radius: 50%;
        display: flex;
        align-items: center;
        justify-content: center;
        transition: all 0.2s ease;
    }

    .close-btn:hover {
        background: #f8f9fa;
        color: #495057;
    }

    .modal-body {
        padding: 24px;
    }

    .form-group {
        margin-bottom: 20px;
    }

    .form-row {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: 16px;
    }

    .form-group label {
        display: block;
        margin-bottom: 8px;
        font-weight: 600;
        color: #495057;
        font-size: 14px;
    }

    .form-group input, .form-group select {
        width: 100%;
        padding: 12px 16px;
        border: 1px solid #ced4da;
        border-radius: 8px;
        font-size: 14px;
        transition: all 0.2s ease;
        box-sizing: border-box;
    }

    .form-group input:focus, .form-group select:focus {
        outline: none;
        border-color: #667eea;
        box-shadow: 0 0 0 3px rgba(102, 126, 234, 0.1);
    }

    .form-actions {
        display: flex;
        gap: 12px;
        justify-content: flex-end;
        margin-top: 24px;
        padding-top: 20px;
        border-top: 1px solid #e9ecef;
    }

    .primary-btn, .secondary-btn {
        padding: 12px 24px;
        border: none;
        border-radius: 8px;
        font-size: 14px;
        font-weight: 600;
        cursor: pointer;
        transition: all 0.3s ease;
    }

    .primary-btn {
        background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
        color: white;
    }

    .primary-btn:hover {
        transform: translateY(-1px);
        box-shadow: 0 6px 12px rgba(102, 126, 234, 0.3);
    }

    .secondary-btn {
        background: #f8f9fa;
        color: #495057;
        border: 1px solid #dee2e6;
    }

    .secondary-btn:hover {
        background: #e9ecef;
        border-color: #adb5bd;
    }

    /* Smart Scheduling Specific Styles */
    .availability-results, .suggestions-results {
        margin-top: 24px;
        padding-top: 24px;
        border-top: 1px solid #e9ecef;
    }

    .availability-results h4, .suggestions-results h4 {
        margin: 0 0 16px 0;
        color: #495057;
        font-size: 18px;
        font-weight: 600;
    }

    .availability-grid {
        display: grid;
        grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
        gap: 16px;
    }

    .availability-card {
        background: #f8f9fa;
        border: 1px solid #dee2e6;
        border-radius: 12px;
        padding: 16px;
    }

    .user-header {
        display: flex;
        align-items: center;
        justify-content: space-between;
        margin-bottom: 16px;
        padding-bottom: 12px;
        border-bottom: 1px solid #dee2e6;
    }

    .user-header h5 {
        margin: 0;
        color: #495057;
        font-size: 16px;
        font-weight: 600;
    }

    .timezone-badge {
        background: #007bff;
        color: white;
        padding: 4px 8px;
        border-radius: 12px;
        font-size: 12px;
        font-weight: 500;
    }

    .time-slots {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: 16px;
    }

    .busy-slots h6, .available-slots h6 {
        margin: 0 0 12px 0;
        font-size: 14px;
        font-weight: 600;
    }

    .busy-slots h6 {
        color: #dc3545;
    }

    .available-slots h6 {
        color: #28a745;
    }

    .time-slot {
        background: white;
        border: 1px solid #dee2e6;
        border-radius: 6px;
        padding: 8px 12px;
        margin-bottom: 8px;
        font-size: 12px;
    }

    .time-slot.busy {
        border-left: 4px solid #dc3545;
    }

    .time-slot.available {
        border-left: 4px solid #28a745;
    }

    .time-slot .time {
        display: block;
        font-weight: 600;
        color: #495057;
    }

    .time-slot .event-title, .time-slot .duration {
        display: block;
        color: #6c757d;
        margin-top: 2px;
    }

    .no-slots {
        color: #6c757d;
        font-style: italic;
        font-size: 12px;
        margin: 0;
    }

    .suggestion-card {
        background: linear-gradient(135deg, #f8f9fa 0%, #e9ecef 100%);
        border: 1px solid #dee2e6;
        border-radius: 12px;
        padding: 20px;
        margin-bottom: 16px;
        transition: all 0.2s ease;
    }

    .suggestion-card:hover {
        transform: translateY(-2px);
        box-shadow: 0 8px 24px rgba(0, 0, 0, 0.1);
    }

    .suggestion-header {
        display: flex;
        align-items: center;
        justify-content: space-between;
        margin-bottom: 16px;
        padding-bottom: 12px;
        border-bottom: 1px solid #dee2e6;
    }

    .suggestion-header h5 {
        margin: 0;
        color: #495057;
        font-size: 16px;
        font-weight: 600;
    }

    .suggested-time {
        background: #007bff;
        color: white;
        padding: 6px 12px;
        border-radius: 8px;
        font-size: 12px;
        font-weight: 500;
    }

    .participants-info {
        margin-bottom: 16px;
    }

    .participant {
        display: flex;
        align-items: center;
        justify-content: space-between;
        padding: 8px 12px;
        background: white;
        border: 1px solid #dee2e6;
        border-radius: 6px;
        margin-bottom: 8px;
    }

    .participant-name {
        font-weight: 600;
        color: #495057;
        font-size: 14px;
    }

    .local-time {
        color: #6c757d;
        font-size: 12px;
    }

    .availability-status {
        font-size: 16px;
    }

    .availability-status.available {
        color: #28a745;
    }

    .availability-status.busy {
        color: #dc3545;
    }

    .create-event-btn {
        background: linear-gradient(135deg, #28a745 0%, #20c997 100%);
        color: white;
        border: none;
        padding: 10px 20px;
        border-radius: 8px;
        font-size: 14px;
        font-weight: 600;
        cursor: pointer;
        transition: all 0.3s ease;
    }

    .create-event-btn:hover {
        transform: translateY(-1px);
        box-shadow: 0 6px 12px rgba(40, 167, 69, 0.3);
    }

    .no-suggestions {
        text-align: center;
        color: #6c757d;
        font-style: italic;
        padding: 20px;
    }

    /* Notifications */
    .notifications-bell {
        position: fixed;
        top: 20px;
        right: 20px;
        z-index: 999;
    }

    .bell-button {
        background: #fff;
        border: 1px solid #dee2e6;
        border-radius: 50%;
        width: 48px;
        height: 48px;
        cursor: pointer;
        font-size: 18px;
        position: relative;
        box-shadow: 0 2px 8px rgba(0, 0, 0, 0.1);
        transition: all 0.2s ease;
    }

    .bell-button:hover {
        transform: scale(1.05);
        box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
    }

    .notification-badge {
        position: absolute;
        top: -5px;
        right: -5px;
        background: #dc3545;
        color: white;
        border-radius: 50%;
        width: 20px;
        height: 20px;
        font-size: 12px;
        font-weight: 600;
        display: flex;
        align-items: center;
        justify-content: center;
    }

    .notifications-dropdown {
        position: absolute;
        top: 55px;
        right: 0;
        background: white;
        border: 1px solid #dee2e6;
        border-radius: 12px;
        width: 350px;
        max-height: 400px;
        overflow-y: auto;
        box-shadow: 0 10px 30px rgba(0, 0, 0, 0.2);
    }

    .notifications-header {
        padding: 16px 20px;
        border-bottom: 1px solid #e9ecef;
        display: flex;
        align-items: center;
        justify-content: space-between;
    }

    .notifications-header h4 {
        margin: 0;
        font-size: 16px;
        font-weight: 600;
        color: #495057;
    }

    .notification-item {
        padding: 16px 20px;
        border-bottom: 1px solid #f8f9fa;
        transition: background-color 0.2s ease;
    }

    .notification-item:hover {
        background: #f8f9fa;
    }

    .notification-item.unread {
        background: #fff3cd;
        border-left: 4px solid #ffc107;
    }

    /* Responsive Design */
    @media (max-width: 768px) {
        .share-modal, .smart-scheduling-modal, .event-actions-modal, .scope-modal, .event-share-modal, .confirm-modal {
            width: 95%;
            margin: 10px;
        }

        .form-row {
            grid-template-columns: 1fr;
        }

        .availability-grid {
            grid-template-columns: 1fr;
        }

        .time-slots {
            grid-template-columns: 1fr;
        }

        .shared-sidebar {
            padding: 16px;
        }

        .notifications-dropdown {
            width: 300px;
        }

        .participant {
            flex-direction: column;
            align-items: flex-start;
            gap: 4px;
        }

        .suggestion-header {
            flex-direction: column;
            align-items: flex-start;
            gap: 8px;
        }
    }

    @media (max-width: 480px) {
        .modal-body {
            padding: 16px;
        }

        .form-actions {
            flex-direction: column;
        }

        .notifications-dropdown {
            width: 280px;
        }

        .shared-calendar-item {
            flex-direction: column;
            align-items: flex-start;
            gap: 8px;
        }
    }

    /* Event Modal Styles */
    .event-modal-overlay, .event-actions-modal-overlay, .scope-modal-overlay, .event-share-modal-overlay, .confirm-modal-overlay {
        position: fixed;
        top: 0;
        left: 0;
        right: 0;
        bottom: 0;
        background: rgba(0, 0, 0, 0.6);
        display: flex;
        align-items: center;
        justify-content: center;
        z-index: 1001;
        backdrop-filter: blur(4px);
    }

    .event-modal, .event-actions-modal, .scope-modal, .event-share-modal, .confirm-modal {
        background: white;
        border-radius: 16px;
        width: 90%;
        max-width: 500px;
        max-height: 90vh;
        overflow-y: auto;
        box-shadow: 0 20px 60px rgba(0, 0, 0, 0.2);
        animation: modalSlideIn 0.3s ease-out;
    }

    .event-details {
        background: #f8fafc;
        padding: 16px;
        border-radius: 8px;
        margin-bottom: 20px;
    }

    .event-details p {
        margin: 8px 0;
        color: #475569;
        font-size: 0.9rem;
    }

    .shared-info {
        color: #059669 !important;
        font-weight: 500;
    }

    .action-buttons {
        display: grid;
        grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
        gap: 12px;
        margin-top: 20px;
    }

    .action-btn {
        padding: 12px 20px;
        border: none;
        border-radius: 8px;
        font-size: 0.9rem;
        font-weight: 500;
        cursor: pointer;
        transition: all 0.3s ease;
        display: flex;
        align-items: center;
        justify-content: center;
        gap: 8px;
    }

    .edit-btn {
        background: linear-gradient(135deg, #3b82f6, #1d4ed8);
        color: white;
    }

    .edit-btn:hover {
        transform: translateY(-2px);
        box-shadow: 0 8px 16px rgba(59, 130, 246, 0.3);
    }

    .delete-btn {
        background: linear-gradient(135deg, #ef4444, #dc2626);
        color: white;
    }

    .delete-btn:hover {
        transform: translateY(-2px);
        box-shadow: 0 8px 16px rgba(239, 68, 68, 0.3);
    }

    .share-btn {
        background: linear-gradient(135deg, #10b981, #059669);
        color: white;
    }

    .share-btn:hover {
        transform: translateY(-2px);
        box-shadow: 0 8px 16px rgba(16, 185, 129, 0.3);
    }

    .schedule-btn {
        background: linear-gradient(135deg, #8b5cf6, #7c3aed);
        color: white;
    }

    .schedule-btn:hover {
        transform: translateY(-2px);
        box-shadow: 0 8px 16px rgba(139, 92, 246, 0.3);
    }

    .scope-buttons {
        display: flex;
        flex-direction: column;
        gap: 12px;
        margin-top: 20px;
    }

    .scope-btn {
        padding: 16px 20px;
        border: 2px solid #e5e7eb;
        border-radius: 8px;
        background: white;
        cursor: pointer;
        transition: all 0.3s ease;
        text-align: left;
        font-weight: 500;
    }

    .scope-btn:hover {
        border-color: #667eea;
        background: #f8fafc;
        transform: translateY(-1px);
    }

    .share-option {
        margin-bottom: 24px;
        padding: 20px;
        border: 1px solid #e5e7eb;
        border-radius: 8px;
        background: #fafafa;
    }

    .share-option h4 {
        margin: 0 0 8px 0;
        color: #374151;
        font-size: 1.1rem;
    }

    .share-option p {
        margin: 0 0 16px 0;
        color: #6b7280;
        font-size: 0.9rem;
    }

    .share-action-btn {
        background: linear-gradient(135deg, #667eea, #764ba2);
        color: white;
        border: none;
        padding: 10px 20px;
        border-radius: 8px;
        font-weight: 500;
        cursor: pointer;
        transition: all 0.3s ease;
    }

    .share-action-btn:hover {
        transform: translateY(-2px);
        box-shadow: 0 6px 12px rgba(102, 126, 234, 0.3);
    }

    .share-divider {
        height: 1px;
        background: #e5e7eb;
        margin: 20px 0;
    }

    .invite-form {
        display: flex;
        gap: 8px;
        flex-wrap: wrap;
        align-items: flex-end;
    }

    .invite-form input {
        flex: 1;
        min-width: 150px;
        padding: 8px 12px;
        border: 1px solid #d1d5db;
        border-radius: 6px;
        font-size: 0.9rem;
    }

    .invite-form select {
        padding: 8px 12px;
        border: 1px solid #d1d5db;
        border-radius: 6px;
        font-size: 0.9rem;
        background: white;
    }

    .btn-danger {
        background: linear-gradient(135deg, #ef4444, #dc2626);
        color: white;
        border: none;
        padding: 10px 20px;
        border-radius: 8px;
        font-weight: 500;
        cursor: pointer;
        transition: all 0.3s ease;
    }

    .btn-danger:hover {
        transform: translateY(-2px);
        box-shadow: 0 6px 12px rgba(239, 68, 68, 0.3);
    }

    .timezone-info {
        margin-top: 16px;
        padding: 12px;
        background: #eff6ff;
        border-radius: 6px;
        border-left: 4px solid #3b82f6;
    }

    .timezone-info small {
        color: #1e40af;
        font-weight: 500;
    }

    .form-error {
        background: linear-gradient(135deg, #fee2e2, #fecaca);
        color: #dc2626;
        padding: 12px 16px;
        border-radius: 8px;
        margin-top: 16px;
        border-left: 4px solid #dc2626;
        font-size: 0.9rem;
        animation: shake 0.5s ease-in-out;
    }

    .success-toast, .error-toast {
        position: fixed;
        top: 20px;
        right: 20px;
        padding: 16px 24px;
        border-radius: 8px;
        color: white;
        font-weight: 500;
        z-index: 1002;
        opacity: 0;
        transform: translateX(100%);
        transition: all 0.3s ease;
    }

    .success-toast {
        background: linear-gradient(135deg, #10b981, #059669);
    }

    .error-toast {
        background: linear-gradient(135deg, #ef4444, #dc2626);
    }

    .success-toast.show, .error-toast.show {
        opacity: 1;
        transform: translateX(0);
    }

    @media (max-width: 640px) {
        .action-buttons {
            grid-template-columns: 1fr;
        }

        .invite-form {
            flex-direction: column;
        }

        .invite-form input,
        .invite-form select {
            min-width: auto;
        }
    }
`;
document.head.appendChild(style);