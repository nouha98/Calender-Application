// time.js (initially empty)
export function formatTimeSlot(slot) {
    const { DateTime } = luxon;
    const start = DateTime.fromISO(slot.start, { zone: 'utc' });
    const end = DateTime.fromISO(slot.end, { zone: 'utc' });
    const format = 'dd/MM/yyyy HH:mm:ss';
    return `${start.toFormat(format)} - ${end.toFormat(format)}`;
}

export function calculateSlotDuration(slot) {
    const start = new Date(slot.start);
    const end = new Date(slot.end);
    return Math.round((end - start) / (1000 * 60));
}

// Make functions available globally for onclick handlers
window.formatTimeSlot = formatTimeSlot;
window.calculateSlotDuration = calculateSlotDuration; 