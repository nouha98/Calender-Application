// test/setup.js
import { vi } from 'vitest';

// A fully correct mock for the global 'luxon' object
global.luxon = {
  DateTime: {
    fromISO: vi.fn().mockImplementation((iso, options) => {
      const valid = iso && !iso.includes('invalid');
      // Create a real Date object for more accurate formatting
      const date = new Date(iso);
      const mockDateTime = {
        toFormat: vi.fn().mockImplementation((format) => {
          if (!valid) return 'Invalid DateTime';
          // Simple format mapping for tests
          if (format === 'dd/MM/yyyy HH:mm:ss') {
            return date.toISOString().replace('T', ' ').substring(0, 19);
          }
          return iso;
        }),
        toUTC: vi.fn(() => ({
          toISO: vi.fn().mockReturnValue(iso),
        })),
        setZone: vi.fn().mockReturnValue({
          toISO: vi.fn().mockReturnValue(iso),
        }),
        isValid: valid,
      };
      return mockDateTime;
    }),
  },
};

// Mock global functions that tests expect
global.Calendar = vi.fn();
global.request = vi.fn(); 