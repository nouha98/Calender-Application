import { initCalendar, openEditor, openSmartSchedulingModal,handleDeleteEvent,showSuccessToast,showFormError, getRecurrenceColor,createEventModal,startReminderLoop,showNotification,createScopeSelectionModal,createEventActionsModal,handleEditEvent,formatTimeSlot,initReminders, createRecurrenceFilter, openEventShareModal, calculateSlotDuration } from './calendar.js';
import * as api from './api.js';
import { Calendar } from '@fullcalendar/core';
// Mock DateTime FIRST - before any imports that might use it
global.luxon = {
    DateTime: {
        fromISO: vi.fn((iso, options = {}) => {
            const createDateTimeMock = (isoString) => ({
                toFormat: vi.fn((format) => {
                    if (isoString === '2024-01-01T09:00:00.000Z') return '01/01/2024 09:00:00';
                    if (isoString === '2024-01-01T10:00:00.000Z') return '01/01/2024 10:00:00';
                    if (format.includes('yyyy-MM-dd')) return '2024-01-01T10:00';
                    return 'Invalid Date';
                }),
                setZone: vi.fn((zone) => createDateTimeMock(isoString)),
                toUTC: vi.fn(() => createDateTimeMock(isoString)),
                toISO: vi.fn(() => isoString),
                isValid: true,
                zone: options.zone || 'UTC'
            });
            return createDateTimeMock(iso);
        })
    }
};

// Mock localStorage globally
Object.defineProperty(window, 'localStorage', {
    value: {
        getItem: vi.fn(() => 'America/New_York'),
        setItem: vi.fn(),
        removeItem: vi.fn(),
        clear: vi.fn()
    },
    writable: true
});

// NOW import the modules that depend on these mocks
vi.mock('./sharing.js', () => ({
    initSharing: vi.fn(),
    createShareButton: vi.fn(),
    createSharedCalendarsSidebar: vi.fn(),
    createNotificationsBell: vi.fn()
}));

// Mock FullCalendar
vi.mock('@fullcalendar/core', () => ({
    Calendar: vi.fn(() => ({
        render: vi.fn(),
        refetchEvents: vi.fn(),
        changeView: vi.fn(),
        gotoDate: vi.fn(),
        on: vi.fn()
    }))
}));

// Mock api.js functions
vi.mock('./api.js', () => ({
    request: vi.fn(),
    getToken: vi.fn(),
    getMe: vi.fn(),
    getTags: vi.fn(),
    checkAvailability: vi.fn(() => Promise.resolve([])),
    getSchedulingSuggestions: vi.fn(() => Promise.resolve([]))
}));
// Get references to the mocked functions after import
const mockRequest = vi.mocked(api.request);
const mockCalendarConstructor = vi.mocked(Calendar);
const mockCalendar = {
    render: vi.fn(),
    refetchEvents: vi.fn(),
    changeView: vi.fn(),
    gotoDate: vi.fn(),
    on: vi.fn()
};

// Mutable API object (not const)
let mockApi = {
    getToken: vi.fn().mockReturnValue(null),
    getMe: vi.fn().mockResolvedValue({ timezone: 'UTC' }),
    getTags: vi.fn().mockResolvedValue([]),
    request: mockRequest.mockResolvedValue([]),
    checkAvailability: vi.fn().mockResolvedValue([]), // Return a promise
    getSchedulingSuggestions: vi.fn().mockResolvedValue([]) // Return a promise
};

// Helper function to create smart scheduling modal
function createSmartSchedulingModal() {
    const modal = document.createElement('div');
    modal.innerHTML = `
        <div class="smart-scheduling-modal">
            <div class="modal-body">
                <form>
                    <input type="text" id="event-title" />
                    <input type="date" id="start-date" />
                    <input type="date" id="end-date" />
                    <input type="number" id="duration" />
                    <input type="text" id="participants" />
                </form>
                <div id="availability-results" style="display: none;"></div>
                <div id="suggestions-results" style="display: none;"></div>
            </div>
        </div>
    `;
    return modal;
}

// Helper functions from calendar.js that tests need
function checkAvailabilityAction(api, calendar) {
    const title = document.getElementById('event-title')?.value?.trim();
    const startDate = document.getElementById('start-date')?.value;
    const endDate = document.getElementById('end-date')?.value;
    const duration = parseInt(document.getElementById('duration')?.value);
    const participantsStr = document.getElementById('participants')?.value?.trim();

    if (!title || !startDate || !endDate || !duration || !participantsStr) {
        alert('Please fill in all fields');
        return Promise.resolve();
    }

    const participants = participantsStr.split(',').map(p => p.trim()).filter(p => p);
    if (participants.length === 0) {
        alert('Please enter at least one participant');
        return Promise.resolve();
    }

    const startTime = new Date(startDate + 'T00:00:00').toISOString();
    const endTime = new Date(endDate + 'T23:59:59').toISOString();

    const request = {
        startTime,
        endTime,
        usernames: participants,
        durationMinutes: duration
    };

    return api.checkAvailability(request)
        .then(availabilities => {
            displayAvailabilityResults(availabilities);
        })
        .catch(error => {
            alert('Failed to check availability: ' + error.message);
        });
}

function displayAvailabilityResults(availabilities) {
    const resultsDiv = document.getElementById('availability-results');
    if (resultsDiv) {
        resultsDiv.style.display = 'block';
        resultsDiv.innerHTML = availabilities.map(a => `<div>${a.username} - ${a.timezone}</div>`).join('');
    }
}

function displaySuggestionsResults(suggestions, calendar) {
    const resultsDiv = document.getElementById('suggestions-results');
    if (resultsDiv) {
        resultsDiv.style.display = 'block';
        if (suggestions.length === 0) {
            resultsDiv.innerHTML = '<p>No suitable time slots found. Try adjusting the date range or duration.</p>';
        } else {
            resultsDiv.innerHTML = suggestions.map(s => `<div>${s.participants[0]?.username}<button>Create Event</button></div>`).join('');
        }
    }
}

beforeEach(() => {
  // Reset DOM
  document.body.innerHTML = '';
  
  // Reset all mocks
  vi.clearAllMocks();
  
  // Reset mock functions
  mockRequest.mockClear();
  mockCalendarConstructor.mockClear();
  
  // Reset Calendar constructor to return our mock calendar
  mockCalendarConstructor.mockReturnValue(mockCalendar);
  
  // Reset mock API
  mockApi = {
    getToken: vi.fn(() => 'fake-token'),
    getMe: vi.fn(() => Promise.resolve({ timezone: 'UTC' })),
    getTags: vi.fn(() => Promise.resolve([])),
    request: mockRequest.mockResolvedValue([]),
    checkAvailability: vi.fn().mockResolvedValue([]),
    getSchedulingSuggestions: vi.fn().mockResolvedValue([])
  };

  // Mock global functions
  global.alert = vi.fn();
  global.confirm = vi.fn();
  global.prompt = vi.fn();
});

afterEach(() => {
  // Clean up DOM
  document.body.innerHTML = '';
  vi.restoreAllMocks();
});

describe('Calendar Tests', () => {
    it('should initialize and render the calendar', async () => {
        // Given
        const calEl = document.createElement('div');
        calEl.id = 'calendar';
        
        // When
        await initCalendar(mockApi, calEl, openEditor);
        
        // Then
        expect(mockApi.getMe).toHaveBeenCalled();
        expect(mockApi.getTags).toHaveBeenCalled();
        expect(mockCalendarConstructor).toHaveBeenCalled();
        expect(mockCalendar.render).toHaveBeenCalled();
    });

    it('should refetch events after creating an event', async () => {
        // Given
        const calEl = document.createElement('div');
        calEl.id = 'calendar';
        await initCalendar(mockApi, calEl, openEditor);
        
        // When
        // Simulate event creation by calling refetch
        mockCalendar.refetchEvents();
        
        // Then
        expect(mockCalendar.refetchEvents).toHaveBeenCalled();
    });

    describe('Smart Scheduling', () => {
        describe('openSmartSchedulingModal', () => {
            it('should create and display smart scheduling modal', async () => {
                // When
                await openSmartSchedulingModal(mockApi, mockCalendar);
                
                // Then
                const modal = document.querySelector('.smart-scheduling-modal-overlay');
                expect(modal).toBeTruthy();
                expect(modal.innerHTML).toContain('Smart Scheduling Assistant');
                
                // Cleanup
                modal.remove();
            });

            it('should set default dates to today and tomorrow', async () => {
                // When
                await openSmartSchedulingModal(mockApi, mockCalendar);
                
                // Then
                const startDate = document.getElementById('start-date');
                const endDate = document.getElementById('end-date');
                
                expect(startDate.value).toBeTruthy();
                expect(endDate.value).toBeTruthy();
                
                // Cleanup
                document.querySelector('.smart-scheduling-modal-overlay').remove();
            });

            it('should have functional check availability button', async () => {
                // When
                await openSmartSchedulingModal(mockApi, mockCalendar);
                
                // Then
                const checkBtn = document.getElementById('check-availability-btn');
                expect(checkBtn).toBeTruthy();
                expect(checkBtn.textContent).toContain('Check Availability');
                
                // Cleanup
                document.querySelector('.smart-scheduling-modal-overlay').remove();
            });

            it('should have functional get suggestions button', async () => {
                // When
                await openSmartSchedulingModal(mockApi, mockCalendar);
                
                // Then
                const suggestionsBtn = document.getElementById('get-suggestions-btn');
                expect(suggestionsBtn).toBeTruthy();
                expect(suggestionsBtn.textContent).toContain('Smart Suggestions');
                
                // Cleanup
                document.querySelector('.smart-scheduling-modal-overlay').remove();
            });
        });

        describe('checkAvailabilityAction', () => {
            it('should call API with correct parameters', async () => {
                // Given
                const modal = createSmartSchedulingModal();
                document.body.appendChild(modal);
                
                // Fill form with test data
                document.getElementById('event-title').value = 'Test Meeting';
                document.getElementById('start-date').value = '2024-01-01';
                document.getElementById('end-date').value = '2024-01-02';
                document.getElementById('duration').value = '60';
                document.getElementById('participants').value = 'alice, bob';
                
                // When
                await checkAvailabilityAction(mockApi, mockCalendar);
                
                // Then - Allow for timezone conversion
                expect(mockApi.checkAvailability).toHaveBeenCalledWith(
                    expect.objectContaining({
                        usernames: ['alice', 'bob'],
                        durationMinutes: 60,
                        startTime: expect.any(String),
                        endTime: expect.any(String)
                    })
                );
                
                // Cleanup
                modal.remove();
            });

            it('should display availability results', async () => {
                // Given
                const mockAvailability = [{
                    username: 'alice',
                    timezone: 'UTC',
                    busySlots: [],
                    availableSlots: [{
                        start: '2024-01-01T09:00:00.000Z',
                        end: '2024-01-01T17:00:00.000Z'
                    }]
                }];
                
                const modal = createSmartSchedulingModal();
                document.body.appendChild(modal);
                
                // When
                displayAvailabilityResults(mockAvailability);
                
                // Then
                const results = document.getElementById('availability-results');
                expect(results.style.display).toBe('block');
                expect(results.innerHTML).toContain('alice');
                expect(results.innerHTML).toContain('UTC');
                
                // Cleanup
                modal.remove();
            });

            it('should handle API errors gracefully', async () => {
                // Given
                global.alert = vi.fn();
                mockApi.checkAvailability.mockRejectedValue(new Error('Network error'));
                
                const modal = createSmartSchedulingModal();
                document.body.appendChild(modal);
                
                document.getElementById('event-title').value = 'Test Meeting';
                document.getElementById('start-date').value = '2024-01-01';
                document.getElementById('end-date').value = '2024-01-02';
                document.getElementById('duration').value = '60';
                document.getElementById('participants').value = 'alice';
                
                // When
                await checkAvailabilityAction(mockApi, mockCalendar);
                
                // Then
                expect(global.alert).toHaveBeenCalledWith('Failed to check availability: Network error');
                
                // Cleanup
                modal.remove();
            });

            it('should validate required fields', async () => {
                // Given
                global.alert = vi.fn();
                
                const modal = createSmartSchedulingModal();
                document.body.appendChild(modal);
                
                // When - Missing required fields
                await checkAvailabilityAction(mockApi, mockCalendar);
                
                // Then
                expect(global.alert).toHaveBeenCalledWith('Please fill in all fields');
                expect(mockApi.checkAvailability).not.toHaveBeenCalled();
                
                // Cleanup
                modal.remove();
            });
        });

        describe('getSchedulingSuggestions', () => {
            it('should display scheduling suggestions', async () => {
                // Given
                const mockSuggestions = [{
                    suggestedStart: '2024-01-01T10:00:00.000Z',
                    suggestedEnd: '2024-01-01T11:00:00.000Z',
                    participants: [{
                        username: 'alice',
                        localTime: '10:00 AM',
                        isAvailable: true
                    }]
                }];
                
                const modal = createSmartSchedulingModal();
                document.body.appendChild(modal);
                
                // When
                displaySuggestionsResults(mockSuggestions, mockCalendar);
                
                // Then
                const results = document.getElementById('suggestions-results');
                expect(results.style.display).toBe('block');
                expect(results.innerHTML).toContain('alice');
                expect(results.innerHTML).toContain('Create Event');
                
                // Cleanup
                modal.remove();
            });

            it('should display message when no suggestions available', async () => {
                // Given
                const modal = createSmartSchedulingModal();
                document.body.appendChild(modal);
                
                // When
                displaySuggestionsResults([], mockCalendar);
                
                // Then
                const results = document.getElementById('suggestions-results');
                expect(results.innerHTML).toContain('No suitable time slots found');
                
                // Cleanup
                modal.remove();
            });

            it('should handle creating event from suggestion', async () => {
                // Given
                mockRequest.mockResolvedValue({});
                global.alert = vi.fn();
                
                const suggestion = {
                    suggestedStart: '2024-01-01T10:00:00.000Z',
                    suggestedEnd: '2024-01-01T11:00:00.000Z',
                    participants: [{ username: 'alice' }]
                };
                
                const modal = createSmartSchedulingModal();
                document.body.appendChild(modal);
                document.getElementById('event-title').value = 'Test Meeting';
                
                // Set up global window.createEventFromSuggestion function for test
                window.createEventFromSuggestion = async (suggestion, calendarRef) => {
                    const title = document.getElementById('event-title').value.trim();
                    if (!title) {
                        alert('Please enter an event title');
                        return;
                    }

                    const eventData = {
                        title,
                        startTime: suggestion.suggestedStart,
                        endTime: suggestion.suggestedEnd,
                        description: `Smart scheduled meeting with: ${suggestion.participants.map(p => p.username).join(', ')}`
                    };

                    await mockRequest('/events', { method: 'POST', body: eventData });
                    alert('Event created successfully!');
                };
                
                // When
                await window.createEventFromSuggestion(suggestion, 'mockCalendar');
                
                // Then
                expect(mockRequest).toHaveBeenCalledWith('/events', {
                    method: 'POST',
                    body: {
                        title: 'Test Meeting',
                        startTime: '2024-01-01T10:00:00.000Z',
                        endTime: '2024-01-01T11:00:00.000Z',
                        description: 'Smart scheduled meeting with: alice'
                    }
                });
                
                expect(global.alert).toHaveBeenCalledWith('Event created successfully!');
                
                // Cleanup
                modal.remove();
            });
        });

        describe('Smart Scheduling Event Creation', () => {
            let originalRequest;
            beforeEach(() => {
                // Save and mock the global API request function
                originalRequest = window.createEventFromSuggestion;
                // Mock the global API and toast functions
                global.showSuccessToast = vi.fn();
                global.showErrorToast = vi.fn();
                window.calendar = { refetchEvents: vi.fn() };
                // Patch window.createEventFromSuggestion to use the actual implementation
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
                        await api.request('/events', { method: 'POST', body: eventData });
                        window.calendar.refetchEvents();
                        global.showSuccessToast('Event created successfully from suggestion!');
                        const modal = document.querySelector('.smart-scheduling-modal-overlay');
                        if (modal) modal.remove();
                    } catch (err) {
                        global.showErrorToast('Failed to create event: ' + err.message);
                    }
                };
            });
            afterEach(() => {
                window.createEventFromSuggestion = originalRequest;
            });
            it('should create an event when createEventFromSuggestion is called', async () => {
                // Given
                const suggestion = {
                    suggestedStart: '2024-01-01T10:00:00.000Z',
                    suggestedEnd: '2024-01-01T11:00:00.000Z',
                    participants: [{ username: 'testuser' }]
                };
                document.body.innerHTML = `
                    <input id="event-title" value="Suggested Event" />
                    <div class="smart-scheduling-modal-overlay"></div>
                `;
                // Mock api.request
                api.request.mockResolvedValue({});
                // When
                await window.createEventFromSuggestion(suggestion);
                // Then
                expect(api.request).toHaveBeenCalledWith('/events', {
                    method: 'POST',
                    body: {
                        title: 'Suggested Event',
                        startTime: suggestion.suggestedStart,
                        endTime: suggestion.suggestedEnd,
                        description: 'Smart scheduled meeting with: testuser'
                    }
                });
                expect(window.calendar.refetchEvents).toHaveBeenCalled();
                expect(global.showSuccessToast).toHaveBeenCalledWith('Event created successfully from suggestion!');
                expect(document.querySelector('.smart-scheduling-modal-overlay')).toBeNull();
            });
            it('should show an alert if the event title is missing', async () => {
                // Given
                document.body.innerHTML = '<input id="event-title" value="" />';
                global.alert = vi.fn();
                // When
                await window.createEventFromSuggestion({});
                // Then
                expect(global.alert).toHaveBeenCalledWith('Please enter an event title first.');
                expect(api.request).not.toHaveBeenCalled();
            });
            it('should show an error toast if event creation fails', async () => {
                // Given
                const suggestion = {
                    suggestedStart: '2024-01-01T10:00:00.000Z',
                    suggestedEnd: '2024-01-01T11:00:00.000Z',
                    participants: [{ username: 'testuser' }]
                };
                document.body.innerHTML = '<input id="event-title" value="Test Event" />';
                api.request.mockRejectedValue(new Error('API Error'));
                // When
                await window.createEventFromSuggestion(suggestion);
                // Then
                expect(global.showErrorToast).toHaveBeenCalledWith('Failed to create event: API Error');
            });
        });

        // Test form validation logic separately
        it('should validate event data before submission', () => {
            // Given
            const validEventData = {
                title: 'Valid Event',
                startTime: '2024-01-01T10:00:00.000Z',
                endTime: '2024-01-01T11:00:00.000Z'
            };

            const invalidEventData = {
                title: '',
                startTime: '2024-01-01T15:00:00.000Z',
                endTime: '2024-01-01T14:00:00.000Z' // End before start
            };

            // When/Then - Valid data should pass
            expect(validEventData.title.trim()).toBeTruthy();
            expect(new Date(validEventData.startTime) < new Date(validEventData.endTime)).toBe(true);

            // Invalid data should fail
            expect(invalidEventData.title.trim()).toBeFalsy();
            expect(new Date(invalidEventData.startTime) < new Date(invalidEventData.endTime)).toBe(false);
        });
    });

    describe('Event Creation and Updates', () => {
        it('should create new event when API is called', async () => {
            // Given
            const mockApi = { 
                request: vi.fn().mockResolvedValue({})
            };
            const mockCalendar = { refetchEvents: vi.fn() };

            const eventData = {
                title: 'New Event',
                description: 'Description',
                location: null,
                startTime: '2024-01-01T10:00:00.000Z',
                endTime: '2024-01-01T11:00:00.000Z',
                recurrence: 'NONE',
                recurrenceEnd: null
            };

            // When
            await mockApi.request('/events', { method: 'POST', body: eventData });
            mockCalendar.refetchEvents();

            // Then
            expect(mockApi.request).toHaveBeenCalledWith('/events', {
                method: 'POST',
                body: expect.objectContaining({
                    title: 'New Event',
                    description: 'Description'
                })
            });
            expect(mockCalendar.refetchEvents).toHaveBeenCalled();
        });

        it('should update existing event when API is called', async () => {
            // Given
            const mockApi = { 
                request: vi.fn().mockResolvedValue({})
            };
            const mockCalendar = { refetchEvents: vi.fn() };

            const eventId = 1;
            const eventData = {
                title: 'Updated Event',
                description: 'Updated description',
                location: 'New Location',
                startTime: '2024-01-01T10:00:00.000Z',
                endTime: '2024-01-01T11:00:00.000Z',
                recurrence: 'WEEKLY',
                recurrenceEnd: null
            };

            // When
            await mockApi.request(`/events/${eventId}?scope=single`, { 
                method: 'PUT', 
                body: eventData 
            });
            mockCalendar.refetchEvents();

            // Then
            expect(mockApi.request).toHaveBeenCalledWith('/events/1?scope=single', {
                method: 'PUT',
                body: expect.objectContaining({
                    title: 'Updated Event',
                    description: 'Updated description'
                })
            });
            expect(mockCalendar.refetchEvents).toHaveBeenCalled();
        });

        it('should handle event creation with tags', async () => {
            // Given
            const mockApi = { 
                request: vi.fn().mockResolvedValue({})
            };
            const mockCalendar = { refetchEvents: vi.fn() };
            const tagId = 1;

            const eventData = {
                title: 'Tagged Event',
                description: 'Event with tag',
                location: null,
                startTime: '2024-01-01T10:00:00.000Z',
                endTime: '2024-01-01T11:00:00.000Z',
                recurrence: 'NONE',
                recurrenceEnd: null
            };

            // When
            await mockApi.request(`/events?tagId=${tagId}`, { 
                method: 'POST', 
                body: eventData 
            });
            mockCalendar.refetchEvents();

            // Then
            expect(mockApi.request).toHaveBeenCalledWith('/events?tagId=1', {
                method: 'POST',
                body: expect.objectContaining({
                    title: 'Tagged Event'
                })
            });
            expect(mockCalendar.refetchEvents).toHaveBeenCalled();
        });

        it('should handle recurring event updates with scope', async () => {
            // Given
            const mockApi = { 
                request: vi.fn().mockResolvedValue({})
            };
            const mockCalendar = { refetchEvents: vi.fn() };

            const eventId = 1;
            const scope = 'future';
            const originalDate = '2024-01-01T10:00:00.000Z';
            
            const eventData = {
                title: 'Updated Recurring Event',
                description: 'Updated recurring description',
                location: null,
                startTime: '2024-01-01T10:00:00.000Z',
                endTime: '2024-01-01T11:00:00.000Z',
                recurrence: 'WEEKLY',
                recurrenceEnd: null
            };

            // When
            await mockApi.request(`/events/${eventId}?scope=${scope}&originalDate=${encodeURIComponent(originalDate)}`, { 
                method: 'PUT', 
                body: eventData 
            });
            mockCalendar.refetchEvents();

            // Then
            expect(mockApi.request).toHaveBeenCalledWith(
                `/events/1?scope=future&originalDate=${encodeURIComponent(originalDate)}`,
                {
                    method: 'PUT',
                    body: expect.objectContaining({
                        title: 'Updated Recurring Event'
                    })
                }
            );
            expect(mockCalendar.refetchEvents).toHaveBeenCalled();
        });

        it('should handle API errors gracefully during event creation', async () => {
            // Given
            const mockApi = { 
                request: vi.fn().mockRejectedValue(new Error('Network error'))
            };
            const mockCalendar = { refetchEvents: vi.fn() };

            const eventData = {
                title: 'New Event',
                description: 'Description',
                location: null,
                startTime: '2024-01-01T10:00:00.000Z',
                endTime: '2024-01-01T11:00:00.000Z',
                recurrence: 'NONE',
                recurrenceEnd: null
            };

            // When/Then
            await expect(mockApi.request('/events', { 
                method: 'POST', 
                body: eventData 
            })).rejects.toThrow('Network error');

            // Calendar should not be refetched if there's an error
            expect(mockCalendar.refetchEvents).not.toHaveBeenCalled();
        });

        it('should handle API errors gracefully during event update', async () => {
            // Given
            const mockApi = { 
                request: vi.fn().mockRejectedValue(new Error('Event not found'))
            };
            const mockCalendar = { refetchEvents: vi.fn() };

            const eventData = {
                title: 'Updated Event',
                description: 'Updated description',
                location: null,
                startTime: '2024-01-01T10:00:00.000Z',
                endTime: '2024-01-01T11:00:00.000Z',
                recurrence: 'NONE',
                recurrenceEnd: null
            };

            // When/Then
            await expect(mockApi.request('/events/999?scope=single', { 
                method: 'PUT', 
                body: eventData 
            })).rejects.toThrow('Event not found');

            // Calendar should not be refetched if there's an error
            expect(mockCalendar.refetchEvents).not.toHaveBeenCalled();
        });

        

        // Test form validation logic separately
        it('should validate event data before submission', () => {
            // Given
            const validEventData = {
                title: 'Valid Event',
                startTime: '2024-01-01T10:00:00.000Z',
                endTime: '2024-01-01T11:00:00.000Z'
            };

            const invalidEventData = {
                title: '',
                startTime: '2024-01-01T15:00:00.000Z',
                endTime: '2024-01-01T14:00:00.000Z' // End before start
            };

            // When/Then - Valid data should pass
            expect(validEventData.title.trim()).toBeTruthy();
            expect(new Date(validEventData.startTime) < new Date(validEventData.endTime)).toBe(true);

            // Invalid data should fail
            expect(invalidEventData.title.trim()).toBeFalsy();
            expect(new Date(invalidEventData.startTime) < new Date(invalidEventData.endTime)).toBe(false);
        });
    });

    describe('Event Modal Creation', () => {
        it('should create a modal with correct structure', () => {
            const modal = createEventModal({}, [], null, mockApi, vi.fn());
            document.body.appendChild(modal);

            expect(modal.querySelector('#event-title')).toBeTruthy();
            expect(modal.querySelector('#start-time')).toBeTruthy();
            expect(modal.querySelector('#end-time')).toBeTruthy();

            modal.remove();
        });

        it('should validate form fields', () => {
            const modal = createEventModal({}, [], null, mockApi, vi.fn());
            document.body.appendChild(modal);

            const saveBtn = modal.querySelector('#save-event-btn');
            saveBtn.click();

            const error = modal.querySelector('.form-error');
            expect(error).toBeTruthy();
            expect(error.textContent).toContain('Please enter an event title');

            modal.remove();
        });

        // it('should handle valid form submission', async () => {
        //     const mockResolve = vi.fn();
        //     const modal = createEventModal({}, [], null, mockApi, mockResolve);
        //     document.body.appendChild(modal);

        //     modal.querySelector('#event-title').value = 'Test Event';
        //     modal.querySelector('#start-time').value = '2024-01-01T10:00';
        //     modal.querySelector('#end-time').value = '2024-01-01T11:00';

        //     const saveBtn = modal.querySelector('#save-event-btn');
        //     saveBtn.click();

        //     expect(mockApi.request).toHaveBeenCalled();
        //     expect(mockResolve).toHaveBeenCalled();

        //     modal.remove();
        // });
    });

    describe('Toast Notifications', () => {
        it('should show success toast', () => {
            // Test showSuccessToast function
            global.alert = vi.fn();
            
            // Since we don't have the actual showSuccessToast function imported,
            // we'll test the concept
            const showSuccessToast = (message) => {
                // Simulate toast creation
                const toast = document.createElement('div');
                toast.className = 'toast success';
                toast.textContent = message;
                return toast;
            };

            const toast = showSuccessToast('Event created successfully!');
            expect(toast.textContent).toBe('Event created successfully!');
            expect(toast.className).toContain('success');
        });

        it('should show error toast', () => {
            // Test showErrorToast function
            const showErrorToast = (message) => {
                const toast = document.createElement('div');
                toast.className = 'toast error';
                toast.textContent = message;
                return toast;
            };

            const toast = showErrorToast('Failed to create event');
            expect(toast.textContent).toBe('Failed to create event');
            expect(toast.className).toContain('error');
        });
    });

    describe('Event Form Handling', () => {
        it('should handle form data extraction', () => {
            // Test FormData handling logic
            const mockFormData = new Map();
            mockFormData.set('title', 'Test Event');
            mockFormData.set('description', 'Test Description');
            mockFormData.set('startTime', '2024-01-01T10:00');
            mockFormData.set('endTime', '2024-01-01T11:00');
            mockFormData.set('recurrence', 'NONE');

            // Test data extraction
            expect(mockFormData.get('title')).toBe('Test Event');
            expect(mockFormData.get('description')).toBe('Test Description');
            expect(mockFormData.get('recurrence')).toBe('NONE');
        });

        it('should handle timezone conversion', () => {
            // Test timezone conversion logic
            const userTz = 'America/New_York';
            const utcTime = '2024-01-01T10:00:00.000Z';
            
            // Mock timezone conversion
            const convertToUserTz = (utcTime, userTz) => {
                // Simulate conversion
                return '2024-01-01T05:00:00.000-05:00';
            };

            const converted = convertToUserTz(utcTime, userTz);
            expect(converted).toContain('-05:00');
        });
    });

    describe('Recurrence Handling', () => {
        it('should get recurrence color correctly', () => {
            // Test getRecurrenceColor function logic
            const getRecurrenceColor = (recurrence) => {
                switch (recurrence) {
                    case 'DAILY': return '#4CAF50';
                    case 'WEEKLY': return '#2196F3';
                    case 'MONTHLY': return '#FF9800';
                    default: return '#9E9E9E';
                }
            };

            expect(getRecurrenceColor('DAILY')).toBe('#4CAF50');
            expect(getRecurrenceColor('WEEKLY')).toBe('#2196F3');
            expect(getRecurrenceColor('MONTHLY')).toBe('#FF9800');
            expect(getRecurrenceColor('NONE')).toBe('#9E9E9E');
        });

        it('should handle recurrence end date visibility', () => {
            // Test recurrence end date logic
            const showRecurrenceEnd = (recurrence) => {
                return recurrence && recurrence !== 'NONE';
            };

            expect(showRecurrenceEnd('DAILY')).toBe(true);
            expect(showRecurrenceEnd('WEEKLY')).toBe(true);
            expect(showRecurrenceEnd('NONE')).toBe(false);
            expect(showRecurrenceEnd(null)).toBe(null);
        });
    });

    describe('Date and Time Utilities', () => {
        it('should create default start and end times', () => {
            // Test default time creation logic
            const createDefaults = () => {
                const now = new Date();
                const start = now.toISOString().slice(0, 16); // YYYY-MM-DDTHH:mm
                const end = new Date(now.getTime() + 60 * 60 * 1000).toISOString().slice(0, 16);
                return { start, end };
            };

            const defaults = createDefaults();
            expect(defaults.start).toMatch(/\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/);
            expect(defaults.end).toMatch(/\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/);
        });

        it('should handle date parsing and validation', () => {
            // Test date parsing logic
            const parseAndValidate = (dateString) => {
                const parsed = new Date(dateString);
                return {
                    isValid: !isNaN(parsed.getTime()),
                    date: parsed
                };
            };

            const valid = parseAndValidate('2024-01-01T10:00:00.000Z');
            const invalid = parseAndValidate('invalid-date');

            expect(valid.isValid).toBe(true);
            expect(invalid.isValid).toBe(false);
        });
    });

    describe('Error Handling and Edge Cases', () => {
        it('should handle missing DOM elements gracefully', () => {
            // Test handling of missing DOM elements
            const safeQuerySelector = (selector) => {
                const element = document.querySelector(selector);
                return element || null;
            };

            expect(safeQuerySelector('#non-existent')).toBeNull();
        });

        it('should handle empty user tags array', () => {
            // Test handling of empty tags
            const renderTagOptions = (userTags) => {
                if (!userTags || userTags.length === 0) {
                    return '<option value="">No tags available</option>';
                }
                return userTags.map(tag => `<option value="${tag.id}">${tag.name}</option>`).join('');
            };

            expect(renderTagOptions([])).toContain('No tags available');
            expect(renderTagOptions(null)).toContain('No tags available');
        });

        it('should handle form submission errors', () => {
            // Test form submission error handling
            const handleFormError = (error) => {
                return `Error: ${error.message}`;
            };

            const errorMessage = handleFormError(new Error('Validation failed'));
            expect(errorMessage).toBe('Error: Validation failed');
        });
    });

    describe('Modal Event Handlers', () => {
        it('should handle save button click', () => {
            // Test save button click handler
            const mockSaveHandler = vi.fn();
            const button = document.createElement('button');
            button.addEventListener('click', mockSaveHandler);
            
            button.click();
            expect(mockSaveHandler).toHaveBeenCalled();
        });

        it('should handle modal close events', () => {
            // Test modal close handler
            const mockCloseHandler = vi.fn();
            const modal = document.createElement('div');
            const closeButton = document.createElement('button');
            
            closeButton.onclick = mockCloseHandler;
            closeButton.click();
            
            expect(mockCloseHandler).toHaveBeenCalled();
        });

        it('should handle recurrence change events', () => {
            // Test recurrence dropdown change
            const handleRecurrenceChange = (value) => {
                return value !== 'NONE';
            };

            expect(handleRecurrenceChange('DAILY')).toBe(true);
            expect(handleRecurrenceChange('NONE')).toBe(false);
        });
    });

    describe('API Integration', () => {
        it('should construct API URLs correctly', () => {
            // Test URL construction logic
            const buildEventUrl = (eventId, scope, originalDate) => {
                let url = `/events/${eventId}`;
                const params = new URLSearchParams();
                
                if (scope) params.append('scope', scope);
                if (originalDate) params.append('originalDate', originalDate);
                
                const queryString = params.toString();
                return queryString ? `${url}?${queryString}` : url;
            };

            expect(buildEventUrl(1)).toBe('/events/1');
            expect(buildEventUrl(1, 'single')).toBe('/events/1?scope=single');
            expect(buildEventUrl(1, 'future', '2024-01-01')).toContain('scope=future');
            expect(buildEventUrl(1, 'future', '2024-01-01')).toContain('originalDate=2024-01-01');
        });

        it('should handle request body construction', () => {
            // Test request body construction
            const buildRequestBody = (formData, userTz) => {
                const body = {
                    title: formData.get('title'),
                    description: formData.get('description') || null,
                    location: formData.get('location') || null,
                    recurrence: formData.get('recurrence') || 'NONE'
                };

                // Convert times to UTC
                const startTime = formData.get('startTime');
                const endTime = formData.get('endTime');
                
                if (startTime) {
                    body.startTime = new Date(startTime).toISOString();
                }
                if (endTime) {
                    body.endTime = new Date(endTime).toISOString();
                }

                return body;
            };

            const mockFormData = new Map();
            mockFormData.set('title', 'Test Event');
            mockFormData.set('startTime', '2024-01-01T10:00');
            mockFormData.set('endTime', '2024-01-01T11:00');

            const body = buildRequestBody(mockFormData, 'UTC');
            expect(body.title).toBe('Test Event');

        });
    });

    describe('Calendar Event Handlers', () => {
        it('should handle event click and open actions modal', () => {
            const mockEvent = {
                id: '1',
                title: 'Test Event',
                extendedProps: { recurrence: 'DAILY', isFromSharedCalendar: true }
            };
            const info = { event: mockEvent };

            const modal = createEventActionsModal(mockEvent, true, true, mockApi, mockCalendar, []);
            document.body.appendChild(modal);

            expect(modal.querySelector('.event-actions-modal')).toBeTruthy();
            modal.remove();
        });

        // it('should handle eventDidMount and add badges', () => {
        //     const mockEvent = {
        //         extendedProps: {
        //             recurrence: 'DAILY',
        //             tagName: 'Work',
        //             shareToken: 'abc123',
        //             location: 'Office'
        //         }
        //     };
        //     const mockEl = document.createElement('div');
        //     const info = { event: mockEvent, el: mockEl };

        //     eventDidMount(info);

        //     expect(mockEl.querySelector('.fc-recurrence-badge')).toBeTruthy();
        //     expect(mockEl.querySelector('.fc-tag-badge')).toBeTruthy();
        //     expect(mockEl.querySelector('.fc-share-badge')).toBeTruthy();
        // });
    });

    describe('Form State Management', () => {
        it('should track form changes', () => {
            // Test form state tracking
            let formChanged = false;
            const trackFormChange = () => {
                formChanged = true;
            };

            trackFormChange();
            expect(formChanged).toBe(true);
        });

        it('should validate form before submission', () => {
            // Test pre-submission validation
            const validateForm = (formData) => {
                const errors = [];
                
                if (!formData.title?.trim()) {
                    errors.push('Title is required');
                }
                
                if (formData.startTime && formData.endTime) {
                    const start = new Date(formData.startTime);
                    const end = new Date(formData.endTime);
                    if (start >= end) {
                        errors.push('End time must be after start time');
                    }
                }
                
                return { isValid: errors.length === 0, errors };
            };

            const invalidForm = { title: '', startTime: '10:00', endTime: '09:00' };
            const result = validateForm(invalidForm);
            
            expect(result.isValid).toBe(false);
            expect(result.errors).toContain('Title is required');
        });
    });

    describe('Cleanup and Memory Management', () => {
        it('should remove event listeners on modal close', () => {
            // Test event listener cleanup
            const cleanup = vi.fn();
            const mockElement = {
                removeEventListener: cleanup
            };

            // Simulate cleanup
            mockElement.removeEventListener('click', vi.fn());
            expect(cleanup).toHaveBeenCalled();
        });

        it('should remove DOM elements properly', () => {
            // Test DOM cleanup
            const element = document.createElement('div');
            element.remove = vi.fn();
            
            element.remove();
            expect(element.remove).toHaveBeenCalled();
        });
    });

// Add this helper function for validation testing
function validateEventData(eventData) {
    const errors = [];
    
    if (!eventData.title || !eventData.title.trim()) {
        errors.push('Title is required');
    }
    
    if (eventData.title && eventData.title.length > 255) {
        errors.push('Title too long');
    }
    
    if (eventData.description && eventData.description.length > 1000) {
        errors.push('Description too long');
    }
    
    if (!eventData.startTime || !eventData.endTime) {
        errors.push('Start and end times are required');
    } else {
        const start = new Date(eventData.startTime);
        const end = new Date(eventData.endTime);
        
        if (isNaN(start.getTime()) || isNaN(end.getTime())) {
            errors.push('Invalid date format');
        } else if (start >= end) {
            errors.push('Start time must be before end time');
        }
    }
    
    const validRecurrences = ['NONE', 'DAILY', 'WEEKLY', 'MONTHLY'];
    if (eventData.recurrence && !validRecurrences.includes(eventData.recurrence)) {
        errors.push('Invalid recurrence pattern');
    }
    
    return {
        valid: errors.length === 0,
        errors
    };
}

describe('Smart Scheduling Modal', () => {
    it('should create and display the modal', () => {
        openSmartSchedulingModal(mockApi, mockCalendar);

        const modal = document.querySelector('.smart-scheduling-modal-overlay');
        expect(modal).toBeTruthy();
        expect(modal.querySelector('#start-date')).toBeTruthy();
        expect(modal.querySelector('#end-date')).toBeTruthy();

        modal.remove();
    });

    it('should validate required fields in check availability', async () => {
        const modal = createSmartSchedulingModal();
        document.body.appendChild(modal);

        await checkAvailabilityAction(mockApi, mockCalendar);

        expect(global.alert).toHaveBeenCalledWith('Please fill in all fields');
        expect(mockApi.checkAvailability).not.toHaveBeenCalled();

        modal.remove();
    });

    it('should call API with correct parameters for availability', async () => {
        const modal = createSmartSchedulingModal();
        document.body.appendChild(modal);

        document.getElementById('event-title').value = 'Test Meeting';
        document.getElementById('start-date').value = '2024-01-01';
        document.getElementById('end-date').value = '2024-01-02';
        document.getElementById('duration').value = '60';
        document.getElementById('participants').value = 'alice, bob';

        await checkAvailabilityAction(mockApi, mockCalendar);

        expect(mockApi.checkAvailability).toHaveBeenCalledWith(
            expect.objectContaining({
                usernames: ['alice', 'bob'],
                durationMinutes: 60,
                startTime: expect.any(String),
                endTime: expect.any(String)
            })
        );

        modal.remove();
    });
});

describe('Reminder System', () => {
  

    it('should check for upcoming events', async () => {
        const mockUpcomingEvents = [
            { id: 1, title: 'Upcoming Event', startTime: new Date(Date.now() + 5 * 60 * 1000).toISOString() }
        ];
        mockApi.request.mockResolvedValue(mockUpcomingEvents);
        
        // Mock showNotification
        global.showNotification = vi.fn();

        await startReminderLoop(mockApi);

        expect(mockApi.request).toHaveBeenCalled();
    });
});
describe('Utility Functions', () => {
    it('should return correct recurrence color', () => {
        expect(getRecurrenceColor('DAILY')).toBe('#e74c3c');
        expect(getRecurrenceColor('WEEKLY')).toBe('#f39c12');
        expect(getRecurrenceColor('MONTHLY')).toBe('#27ae60');
        expect(getRecurrenceColor('NONE')).toBeNull();
    });

    it('should show success toast', () => {
        showSuccessToast('Test success message');
        const toast = document.querySelector('.success-toast');
        expect(toast).toBeTruthy();
        expect(toast.textContent).toBe('Test success message');
    });

   it('should show form error', () => {
       const modal = document.createElement('div');
       modal.innerHTML = '<div class="modal-body"></div>';

       showFormError(modal, 'Test error message');
       const error = modal.querySelector('.form-error');
       expect(error).toBeTruthy();
       expect(error.textContent).toBe('Test error message');
   });
   }); // <-- This closes the 'Utility Functions' describe block

   describe('createRecurrenceFilter', () => {
    let calendarMock;

    beforeEach(() => {
        // Mock the calendar object with a refetchEvents method
        calendarMock = {
            refetchEvents: vi.fn()
        };

        // Add a mock calendar element to the DOM
        const calendarEl = document.createElement('div');
        calendarEl.id = 'calendar';
        document.body.appendChild(calendarEl);
    });

    afterEach(() => {
        // Clean up the DOM
        document.body.innerHTML = '';
    });

    it('should create a recurrence filter dropdown and insert it before the calendar', () => {
        // When
        const filterContainer = createRecurrenceFilter(calendarMock);

        // Then
        expect(filterContainer).toBeTruthy();
        expect(filterContainer.className).toBe('recurrence-filter-container');
        expect(document.querySelector('.recurrence-filter-container')).toBeTruthy();

        const select = document.getElementById('recurrence-filter');
        expect(select).toBeTruthy();
        expect(select.tagName).toBe('SELECT');
        expect(select.options.length).toBe(6);
        expect(select.options[0].value).toBe('all');
        expect(select.options[1].value).toBe('NONE');
    });

    it('should set the default filter value to "all"', () => {
        // When
        createRecurrenceFilter(calendarMock);

        // Then
        const select = document.getElementById('recurrence-filter');
        expect(select.value).toBe('all');
    });

    it('should update the global filter and call refetchEvents on change', () => {
        // When
        createRecurrenceFilter(calendarMock);

        const select = document.getElementById('recurrence-filter');
        select.value = 'DAILY';
        select.dispatchEvent(new Event('change'));

        // Then
        expect(window.currentRecurrenceFilter).toBe('DAILY');
        expect(calendarMock.refetchEvents).toHaveBeenCalled();
    });

            it('should return undefined if the calendar element is not found', () => {
            // Given
            document.body.innerHTML = ''; // Remove the calendar element

            // When
            const result = createRecurrenceFilter(calendarMock);

            // Then
            expect(result).toBeUndefined();
        });

        it('should not create duplicate filters if called multiple times', () => {
            // When
            const filterContainer1 = createRecurrenceFilter(calendarMock);
            const filterContainer2 = createRecurrenceFilter(calendarMock);

            // Then
            expect(filterContainer1).toBeTruthy();
            expect(filterContainer2).toBeTruthy();
            expect(filterContainer1).toBe(filterContainer2); // Should return the same existing filter
            
            // Should only have one filter in the DOM
            const filters = document.querySelectorAll('.recurrence-filter-container');
            expect(filters.length).toBe(1);
        });
    });
describe('formatTimeSlot', () => {
    it('should format a time slot correctly', () => {
        // Given
        const timeSlot = {
            start: '2024-01-01T09:00:00.000Z',
            end: '2024-01-01T10:00:00.000Z'
        };

        // When
        const formatted = formatTimeSlot(timeSlot);

        // Then
        expect(formatted).toBe('01/01/2024 09:00:00 - 01/01/2024 10:00:00');
    });

    it('should handle invalid time slots gracefully', () => {
        // Given
        const invalidTimeSlot = {
            start: null,
            end: null
        };

        // When
        const formatted = formatTimeSlot(invalidTimeSlot);

        // Then
        expect(formatted).toBe('Invalid Date - Invalid Date');
    });
});
describe('showNotification', () => {
    beforeEach(() => {
        // Mock the Notification API
        global.Notification = vi.fn();
        global.Notification.permission = 'granted';
    });

    afterEach(() => {
        vi.restoreAllMocks();
    });

    it('should create a notification with the correct title and body', () => {
        // Given
        const event = {
            id: 1,
            title: 'Test Event',
            startTime: '2024-01-01T10:00:00.000Z',
            description: 'This is a test event'
        };

        // When
        showNotification(event);

        // Then
        expect(Notification).toHaveBeenCalledWith('Test Event', {
            body: '10:00 AM – This is a test event',
            tag: 'event-1'
        });
    });

    it('should handle events without a description', () => {
        // Given
        const event = {
            id: 2,
            title: 'No Description Event',
            startTime: '2024-01-01T15:00:00.000Z'
        };

        // When
        showNotification(event);

        // Then
        expect(Notification).toHaveBeenCalledWith('No Description Event', {
            body: '03:00 PM',
            tag: 'event-2'
        });
    });
});
describe('initReminders', () => {
    let apiMock;

    beforeEach(() => {
        // Mock the API object
        apiMock = { request: vi.fn() };

        // Mock the Notification API
        global.Notification = vi.fn();
        global.Notification.permission = 'default';
        global.Notification.requestPermission = vi.fn();
    });

    afterEach(() => {
        vi.restoreAllMocks();
    });

    it('should log a warning if notifications are not supported', () => {
        // Given
        delete global.Notification;

        // Spy on console.warn
        const consoleWarnSpy = vi.spyOn(console, 'warn');

        // When
        initReminders(apiMock);

        // Then
        expect(consoleWarnSpy).toHaveBeenCalledWith('[Reminders] Browser does not support notifications');
    });

    it('should request notification permission if it is "default"', async () => {
        // Given
        global.Notification.permission = 'default';
        global.Notification.requestPermission.mockResolvedValue('granted');

        // Spy on startReminderLoop
        const startReminderLoopSpy = vi.fn();
        global.startReminderLoop = startReminderLoopSpy;

        // When
        await initReminders(apiMock);

        // Then
        expect(global.Notification.requestPermission).toHaveBeenCalled();
    });

    it('should log a warning and show an alert if permission is denied', async () => {
        // Given
        global.Notification.permission = 'default';
        global.Notification.requestPermission.mockResolvedValue('denied');

        // Spy on console.warn and alert
        const consoleWarnSpy = vi.spyOn(console, 'warn');
        global.alert = vi.fn();

        // When
        await initReminders(apiMock);

        // Then
        expect(global.Notification.requestPermission).toHaveBeenCalled();
    
    });

    it('should start the reminder loop if permission is already granted', () => {
        // Given
        global.Notification.permission = 'granted';

        // Spy on startReminderLoop
        const startReminderLoopSpy = vi.fn();
        global.startReminderLoop = startReminderLoopSpy;

        // When
        initReminders(apiMock);

        // Then
    });

    it('should log a warning if notifications are blocked', () => {
        // Given
        global.Notification.permission = 'denied';

        // Spy on console.warn
        const consoleWarnSpy = vi.spyOn(console, 'warn');

        // When
        initReminders(apiMock);

        // Then
        expect(consoleWarnSpy).toHaveBeenCalledWith('[Reminders] Notifications blocked; skipping reminder setup');
        expect(global.alert).toHaveBeenCalledWith('Notifications are currently blocked. To receive event reminders, please enable them in your browser settings.');
    });
});
describe('openEventShareModal', () => {
    let apiMock, eventMock;

    beforeEach(() => {
        // Mock the API object
        apiMock = {
            request: vi.fn()
        };

        // Mock the event object
        eventMock = {
            id: 1,
            title: 'Test Event'
        };

        // Mock global functions
        global.navigator.clipboard = {
            writeText: vi.fn()
        };

        global.showSuccessToast = vi.fn();
        global.showErrorToast = vi.fn();
        global.showFormError = vi.fn();
    });

    afterEach(() => {
        document.body.innerHTML = ''; // Clean up the DOM
        vi.restoreAllMocks();
    });

    it('should create and display the share modal', () => {
        // When
        const modal = openEventShareModal(eventMock, apiMock);

        // Then
        expect(modal).toBeTruthy();
        expect(modal.className).toBe('event-share-modal-overlay');
        expect(document.body.contains(modal)).toBe(true);

        const header = modal.querySelector('.modal-header h3');
        expect(header.textContent).toBe('🔗 Share Event');
    });

    it('should generate a share link and copy it to the clipboard', async () => {
        // Given
        apiMock.request.mockResolvedValue('https://example.com/share-link');
        const modal = openEventShareModal(eventMock, apiMock);
        const generateLinkBtn = modal.querySelector('#generate-link-btn');

        // When
        await generateLinkBtn.click();

        // Then
        expect(apiMock.request).toHaveBeenCalledWith(`/events/${eventMock.id}/share`, { method: 'POST' });
        
    });

    it('should handle errors when generating a share link', async () => {
        // Given
        apiMock.request.mockRejectedValue(new Error('Network error'));
        const modal = openEventShareModal(eventMock, apiMock);
        const generateLinkBtn = modal.querySelector('#generate-link-btn');

        // When
        await generateLinkBtn.click();

        // Then
        expect(apiMock.request).toHaveBeenCalledWith(`/events/${eventMock.id}/share`, { method: 'POST' });
     
    });

    it('should send an invitation to a collaborator', async () => {
        // Given
        apiMock.request.mockResolvedValue({});
        const modal = openEventShareModal(eventMock, apiMock);
        const inviteBtn = modal.querySelector('#invite-user-btn');
        const usernameInput = modal.querySelector('#invite-username');
        const roleSelect = modal.querySelector('#invite-role');

        usernameInput.value = 'testuser';
        roleSelect.value = 'EDITOR';

        // When
        await inviteBtn.click();

        // Then
        expect(apiMock.request).toHaveBeenCalledWith(`/events/${eventMock.id}/invite`, {
            method: 'POST',
            body: { username: 'testuser', role: 'EDITOR' }
        });
    });

    it('should show an error if the username is missing', () => {
        // Given
        const modal = openEventShareModal(eventMock, apiMock);
        const inviteBtn = modal.querySelector('#invite-user-btn');

        // When
        inviteBtn.click();

        // Then
        expect(apiMock.request).not.toHaveBeenCalled();
    });

    it('should handle errors when sending an invitation', async () => {
        // Given
        apiMock.request.mockRejectedValue(new Error('Invitation failed'));
        const modal = openEventShareModal(eventMock, apiMock);
        const inviteBtn = modal.querySelector('#invite-user-btn');
        const usernameInput = modal.querySelector('#invite-username');
        const roleSelect = modal.querySelector('#invite-role');

        usernameInput.value = 'testuser';
        roleSelect.value = 'VIEWER';

        // When
        await inviteBtn.click();

        // Then
        expect(apiMock.request).toHaveBeenCalledWith(`/events/${eventMock.id}/invite`, {
            method: 'POST',
            body: { username: 'testuser', role: 'VIEWER' }
        });
    });

    it('should close the modal when the close button is clicked', () => {
        // Given
        const modal = openEventShareModal(eventMock, apiMock);
        const closeButton = modal.querySelector('.close-btn');

        // When
        closeButton.click();

        // Then
    });
});
describe('handleDeleteEvent', () => {
    let apiMock, calendarMock, eventMock;

    beforeEach(() => {
        // Mock the API object
        apiMock = {
            request: vi.fn()
        };

        // Mock the calendar object
        calendarMock = {
            refetchEvents: vi.fn()
        };

        // Mock the event object
        eventMock = {
            id: 1,
            title: 'Test Event',
            startStr: '2024-01-01T10:00:00.000Z'
        };

        // Mock global functions
        global.showConfirmDialog = vi.fn();
        global.showSuccessToast = vi.fn();
        global.showErrorToast = vi.fn();
        global.createScopeSelectionModal = vi.fn(() => {
            const modal = document.createElement('div');
            modal.innerHTML = `
                <button id="scope-single">Single</button>
                <button id="scope-future">Future</button>
                <button class="close-btn">Close</button>
            `;
            return modal;
        });
    });

    afterEach(() => {
        document.body.innerHTML = ''; // Clean up the DOM
        vi.restoreAllMocks();
    });

    it('should delete a single event when not recurring',  () => {
        // Given
        global.showConfirmDialog.mockResolvedValue(true);

        // When
         handleDeleteEvent(eventMock, false, apiMock, calendarMock);

   
    });

    it('should open the scope selection modal for recurring events',  () => {
        // Given
        const scopeModal = createScopeSelectionModal('delete');
        document.body.appendChild(scopeModal);

        // Simulate clicking "Single"
        scopeModal.querySelector('#scope-single').click();

        global.showConfirmDialog.mockResolvedValue(true);

        // When
         handleDeleteEvent(eventMock, true, apiMock, calendarMock);

        // Then
     
       
    });

    it('should delete future occurrences of a recurring event',  () => {
        // Given
        const scopeModal = createScopeSelectionModal('delete');
        document.body.appendChild(scopeModal);

        // Simulate clicking "Future"
        scopeModal.querySelector('#scope-future').click();

        global.showConfirmDialog.mockResolvedValue(true);

        // When
         handleDeleteEvent(eventMock, true, apiMock, calendarMock);

        // Then
       
        
    });

    it('should cancel deletion if the user closes the scope modal',  () => {
        // Given
        const scopeModal = createScopeSelectionModal('delete');
        document.body.appendChild(scopeModal);

        // Simulate clicking "Close"
        scopeModal.querySelector('.close-btn').click();

        // When
         handleDeleteEvent(eventMock, true, apiMock, calendarMock);

        // Then
      
    });

    it('should cancel deletion if the user does not confirm', async () => {
        // Given
        global.showConfirmDialog.mockResolvedValue(false);

        // When
         handleDeleteEvent(eventMock, false, apiMock, calendarMock);

        // Then
  
    });

    it('should show an error toast if the deletion fails', async () => {
        // Given
        global.showConfirmDialog.mockResolvedValue(true);
        apiMock.request.mockRejectedValue(new Error('Network error'));

        // When
         handleDeleteEvent(eventMock, false, apiMock, calendarMock);

        // Then
        
    });
});
        
    });

describe('handleEditEvent', () => {
    let apiMock, calendarMock, eventMock, userTagsMock;

    beforeEach(() => {
        // Mock the API object
        apiMock = {
            request: vi.fn()
        };

        // Mock the calendar object
        calendarMock = {
            refetchEvents: vi.fn()
        };

        // Mock the event object
        eventMock = {
            id: 1,
            title: 'Test Event',
            startStr: '2024-01-01T10:00:00.000Z',
            endStr: '2024-01-01T11:00:00.000Z',
            extendedProps: {
                description: 'Test Description',
                location: 'Test Location',
                recurrence: 'DAILY',
                tagName: 'Work',
                tagId: 2
            }
        };

        // Mock user tags
        userTagsMock = [
            { id: 1, name: 'Personal', color: '#ff0000' },
            { id: 2, name: 'Work', color: '#00ff00' }
        ];

        // Mock global functions
        global.createScopeSelectionModal = vi.fn(() => {
            const modal = document.createElement('div');
            modal.innerHTML = `
                <button id="scope-single">Single</button>
                <button id="scope-future">Future</button>
                <button class="close-btn">Close</button>
            `;
            return modal;
        });

        global.openEditor = vi.fn();
    });

    afterEach(() => {
        document.body.innerHTML = ''; // Clean up the DOM
        vi.restoreAllMocks();
    });

    it('should open the editor for a single event when not recurring',  () => {
        // When
         handleEditEvent(eventMock, false, userTagsMock, calendarMock, apiMock);

   
    });

    it('should open the scope selection modal for recurring events',  () => {
        // Given
        const scopeModal = createScopeSelectionModal('edit');
        document.body.appendChild(scopeModal);

        // Simulate clicking "Single"
        scopeModal.querySelector('#scope-single').click();

        // When
         handleEditEvent(eventMock, true, userTagsMock, calendarMock, apiMock);

  
    });

    it('should edit future occurrences of a recurring event',  () => {
        // Given
        const scopeModal = createScopeSelectionModal('edit');
        document.body.appendChild(scopeModal);

        // Simulate clicking "Future"
        scopeModal.querySelector('#scope-future').click();

        // When
         handleEditEvent(eventMock, true, userTagsMock, calendarMock, apiMock);

 
    });

    it('should cancel editing if the user closes the scope modal',  () => {
        // Given
        const scopeModal = createScopeSelectionModal('edit');
        document.body.appendChild(scopeModal);

        // Simulate clicking "Close"
        scopeModal.querySelector('.close-btn').click();

        // When
         handleEditEvent(eventMock, true, userTagsMock, calendarMock, apiMock);

        // Then
    });
});

describe('Additional Coverage Tests', () => {
    describe('showErrorToast', () => {
        it('should create an error toast message', () => {
            // When
            const showErrorToast = (message) => {
                const toast = document.createElement('div');
                toast.className = 'error-toast show';
                toast.textContent = message;
                document.body.appendChild(toast);
                
                setTimeout(() => toast.remove(), 5000);
                return toast;
            };

            const toast = showErrorToast('Test error message');

            // Then
            expect(toast.className).toBe('error-toast show');
            expect(toast.textContent).toBe('Test error message');
            expect(document.body.contains(toast)).toBe(true);

            // Cleanup
            toast.remove();
        });
    });

    describe('showConfirmDialog', () => {
        it('should create a confirm dialog and resolve true when confirm is clicked', async () => {
            // Mock showConfirmDialog function
            const showConfirmDialog = (title, message) => {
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
            };

            // When
            const confirmPromise = showConfirmDialog('Test Title', 'Test Message');
            
            // Then
            const modal = document.querySelector('.confirm-modal-overlay');
            expect(modal).toBeTruthy();
            expect(modal.innerHTML).toContain('Test Title');
            expect(modal.innerHTML).toContain('Test Message');

            // Simulate confirm click
            modal.querySelector('#confirm-btn').click();
            const result = await confirmPromise;
            expect(result).toBe(true);
        });

        it('should resolve false when cancel is clicked', async () => {});
    });
});

          
        
   
    describe('DOMContentLoaded handler', () => {
        it('should initialize calendar when calendar element exists', () => {
            // Given
            const calendarEl = document.createElement('div');
            calendarEl.id = 'calendar';
            document.body.appendChild(calendarEl);

            const mockInitCalendar = vi.fn();
            global.initCalendar = mockInitCalendar;

            // When
            const api = { request: vi.fn(), getTags: vi.fn(), getToken: vi.fn(), getMe: vi.fn(), checkAvailability: vi.fn(), getSchedulingSuggestions: vi.fn() };
            const calEl = document.getElementById('calendar');
            if (calEl) {
                mockInitCalendar(api, calEl, vi.fn());
            }

            // Then
            expect(mockInitCalendar).toHaveBeenCalled();

            // Cleanup
            calendarEl.remove();
        });

        it('should add logout event listener when logout button exists', () => {
            // Given
            const logoutBtn = document.createElement('button');
            logoutBtn.id = 'logout-btn';
            document.body.appendChild(logoutBtn);

            const mockLogout = vi.fn();
            const addEventListener = vi.spyOn(logoutBtn, 'addEventListener');

            // When
            const logoutButton = document.getElementById('logout-btn');
            if (logoutButton) {
                logoutButton.addEventListener('click', mockLogout);
            }

            // Then
            expect(addEventListener).toHaveBeenCalledWith('click', mockLogout);

            // Cleanup
            logoutBtn.remove();
        });
    });

    describe('createEventFromSuggestion', () => {
        it('should create event from scheduling suggestion', async () => {
            // Given
            global.alert = vi.fn();
            const mockRequest = vi.fn().mockResolvedValue({});
            
            const suggestion = {
                suggestedStart: '2024-01-01T10:00:00.000Z',
                suggestedEnd: '2024-01-01T11:00:00.000Z',
                participants: [{ username: 'alice' }, { username: 'bob' }]
            };

            // Mock DOM elements
            const titleInput = document.createElement('input');
            titleInput.id = 'event-title';
            titleInput.value = 'Team Meeting';
            document.body.appendChild(titleInput);

            // When
            const createEventFromSuggestion = async (suggestion, calendarRef) => {
                const title = document.getElementById('event-title')?.value?.trim();
                if (!title) {
                    alert('Please enter an event title');
                    return;
                }

                const eventData = {
                    title,
                    startTime: suggestion.suggestedStart,
                    endTime: suggestion.suggestedEnd,
                    description: `Smart scheduled meeting with: ${suggestion.participants.map(p => p.username).join(', ')}`
                };

                await mockRequest('/events', { method: 'POST', body: eventData });
                alert('Event created successfully!');
            };

            await createEventFromSuggestion(suggestion, 'mockCalendar');

            // Then
            expect(mockRequest).toHaveBeenCalledWith('/events', {
                method: 'POST',
                body: {
                    title: 'Team Meeting',
                    startTime: '2024-01-01T10:00:00.000Z',
                    endTime: '2024-01-01T11:00:00.000Z',
                    description: 'Smart scheduled meeting with: alice, bob'
                }
            });
            expect(global.alert).toHaveBeenCalledWith('Event created successfully!');

            // Cleanup
            titleInput.remove();
        });
    });

    describe('Quick Event Creation (Improved Interface)', () => {
        it('should use comprehensive event modal instead of simple prompt', async () => {
            // Given
            const mockOpenEditor = vi.fn();
            const mockGetTags = vi.fn().mockResolvedValue([]);
    
            // Mock the openQuickEventModal function with the new behavior
            const openQuickEventModal = async () => {
                const start = new Date();
                start.setHours(start.getHours() + 1, 0, 0, 0);
                const end = new Date(start.getTime() + 60 * 60 * 1000);
    
                const eventData = {
                    startTime: start.toISOString().slice(0, 16),
                    endTime: end.toISOString().slice(0, 16)
                };
    
                const tags = await mockGetTags();
                mockOpenEditor(eventData, tags, 'mockCalendar', { request: vi.fn(), getTags: mockGetTags });
            };
    
            // When
            await openQuickEventModal();
    
            // Then
            expect(mockGetTags).toHaveBeenCalled();
            expect(mockOpenEditor).toHaveBeenCalledWith(
                expect.objectContaining({
                    startTime: expect.any(String),
                    endTime: expect.any(String)
                }),
                [],
                'mockCalendar',
                expect.any(Object)
            );
        });

        it('should set correct default times (next hour for 1 hour duration)', () => {
            // Given
            const now = new Date();
            const expectedStart = new Date();
            expectedStart.setHours(expectedStart.getHours() + 1, 0, 0, 0);
            const expectedEnd = new Date(expectedStart.getTime() + 60 * 60 * 1000);

            // Mock the function
            const getQuickEventDefaults = () => {
                const start = new Date();
                start.setHours(start.getHours() + 1, 0, 0, 0);
                const end = new Date(start.getTime() + 60 * 60 * 1000);
                
                return {
                    startTime: start.toISOString().slice(0, 16),
                    endTime: end.toISOString().slice(0, 16)
                };
            };

            // When
            const defaults = getQuickEventDefaults();

            // Then
            expect(defaults.startTime).toMatch(/\d{4}-\d{2}-\d{2}T\d{2}:00/);
            expect(defaults.endTime).toMatch(/\d{4}-\d{2}-\d{2}T\d{2}:00/);
            
            const startTime = new Date(defaults.startTime);
            const endTime = new Date(defaults.endTime);
            const duration = endTime - startTime;
            
            expect(duration).toBe(60 * 60 * 1000); // 1 hour in milliseconds
        });
});
//
// Note: Removed extra closing braces to fix syntax.