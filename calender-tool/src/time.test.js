// time.test.js
import { vi } from 'vitest';
import { formatTimeSlot, calculateSlotDuration } from './time.js';

// Mock luxon globally for time.js tests
global.luxon = {
  DateTime: {
    fromISO: vi.fn(),
  },
};

describe('Time Utilities', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    describe('formatTimeSlot', () => {
        it('should format time slots correctly', () => {
            // Given
            const slot = {
                start: '2024-01-01T10:00:00.000Z',
                end: '2024-01-01T11:00:00.000Z'
            };

            const mockStart = { toFormat: vi.fn().mockReturnValue('01/01/2024 10:00:00') };
            const mockEnd = { toFormat: vi.fn().mockReturnValue('01/01/2024 11:00:00') };

            global.luxon.DateTime.fromISO.mockImplementation((iso) => {
                if (iso === slot.start) return mockStart;
                if (iso === slot.end) return mockEnd;
            });

            // When
            const result = formatTimeSlot(slot);

            // Then
            expect(result).toBe('01/01/2024 10:00:00 - 01/01/2024 11:00:00');
            expect(global.luxon.DateTime.fromISO).toHaveBeenCalledWith(slot.start, { zone: 'utc' });
            expect(global.luxon.DateTime.fromISO).toHaveBeenCalledWith(slot.end, { zone: 'utc' });
            expect(mockStart.toFormat).toHaveBeenCalledWith('dd/MM/yyyy HH:mm:ss');
            expect(mockEnd.toFormat).toHaveBeenCalledWith('dd/MM/yyyy HH:mm:ss');
        });
    });

    describe('calculateSlotDuration', () => {
        it('should calculate slot duration correctly', () => {
            // Given
            const slot = {
                start: '2024-01-01T10:00:00.000Z',
                end: '2024-01-01T11:00:00.000Z'
            };

            // When
            const duration = calculateSlotDuration(slot);

            // Then
            expect(duration).toBe(60);
        });
    });
}); 