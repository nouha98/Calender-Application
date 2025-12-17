package com.example.calenderservice.service;

import com.example.calenderservice.Dto.*;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.entity.CalendarShare;
import com.example.calenderservice.repository.*;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AvailabilityService {

    private final EventRepository eventRepo;
    private final UserRepository userRepo;
    private final CalendarShareRepository shareRepo;

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepo.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }

    public List<AvailabilityDto> getAvailability(AvailabilityRequest request) {
        User currentUser = getCurrentUser();
        List<AvailabilityDto> availabilities = new ArrayList<>();

        for (String username : request.usernames()) {
            User targetUser = userRepo.findByUsername(username)
                    .orElseThrow(() -> new EntityNotFoundException("User not found: " + username));

            // Check if current user has access to target user's calendar
            if (!hasCalendarAccess(currentUser, targetUser)) {
                throw new IllegalArgumentException("No access to calendar of user: " + username);
            }

            AvailabilityDto availability = calculateUserAvailability(targetUser, request.startTime(), request.endTime());
            availabilities.add(availability);
        }

        return availabilities;
    }

    public List<SchedulingSuggestion> getSchedulingSuggestions(AvailabilityRequest request) {
        List<AvailabilityDto> availabilities = getAvailability(request);
        
        if (request.durationMinutes() == null || request.durationMinutes() <= 0) {
            throw new IllegalArgumentException("Duration in minutes is required for suggestions");
        }

        return findBestTimeSlots(availabilities, request);
    }

    private AvailabilityDto calculateUserAvailability(User user, ZonedDateTime start, ZonedDateTime end) {
        // Convert request times to the user's timezone for accurate querying
        ZoneId userTimeZone = user.getTimezone() != null ? 
            ZoneId.of(user.getTimezone()) : ZoneId.systemDefault();
        
        ZonedDateTime startInUserTz = start.withZoneSameInstant(userTimeZone);
        ZonedDateTime endInUserTz = end.withZoneSameInstant(userTimeZone);

        // Get user's events in the time range (including shared calendar events if they have any)
        List<com.example.calenderservice.entity.Event> events = eventRepo.findForUserOrCollaboratorOrSharedCalendars(
                user.getUsername(), startInUserTz, endInUserTz);

        List<AvailabilityDto.TimeSlot> busySlots = events.stream()
                .map(event -> {
                    // Convert event times to user's timezone for display
                    ZonedDateTime eventStartInUserTz = event.getStartTime().withZoneSameInstant(userTimeZone);
                    ZonedDateTime eventEndInUserTz = event.getEndTime().withZoneSameInstant(userTimeZone);
                    
                    return AvailabilityDto.TimeSlot.builder()
                            .start(eventStartInUserTz)
                            .end(eventEndInUserTz)
                            .eventTitle(event.getTitle())
                            .build();
                })
                .collect(Collectors.toList());

        // Calculate available slots (gaps between busy slots) in user's timezone
        List<AvailabilityDto.TimeSlot> availableSlots = calculateAvailableSlots(startInUserTz, endInUserTz, busySlots);

        return AvailabilityDto.builder()
                .username(user.getUsername())
                .timezone(user.getTimezone())
                .busySlots(busySlots)
                .availableSlots(availableSlots)
                .build();
    }

    private List<AvailabilityDto.TimeSlot> calculateAvailableSlots(
            ZonedDateTime start, ZonedDateTime end, List<AvailabilityDto.TimeSlot> busySlots) {
        
        List<AvailabilityDto.TimeSlot> availableSlots = new ArrayList<>();
        
        // Sort busy slots by start time
        List<AvailabilityDto.TimeSlot> sortedBusy = busySlots.stream()
                .sorted(Comparator.comparing(AvailabilityDto.TimeSlot::start))
                .collect(Collectors.toList());

        ZonedDateTime currentTime = start;
        
        for (AvailabilityDto.TimeSlot busy : sortedBusy) {
            // If there's a gap before this busy slot
            if (currentTime.isBefore(busy.start())) {
                availableSlots.add(AvailabilityDto.TimeSlot.builder()
                        .start(currentTime)
                        .end(busy.start())
                        .build());
            }
            
            // Move current time to end of busy slot
            if (busy.end().isAfter(currentTime)) {
                currentTime = busy.end();
            }
        }
        
        // Add final available slot if there's time left
        if (currentTime.isBefore(end)) {
            availableSlots.add(AvailabilityDto.TimeSlot.builder()
                    .start(currentTime)
                    .end(end)
                    .build());
        }

        return availableSlots;
    }

    private List<SchedulingSuggestion> findBestTimeSlots(
            List<AvailabilityDto> availabilities, AvailabilityRequest request) {
        
        List<SchedulingSuggestion> suggestions = new ArrayList<>();
        long durationMillis = request.durationMinutes() * 60 * 1000L;

        // Find overlapping available time slots for all users
        List<AvailabilityDto.TimeSlot> commonSlots = findCommonAvailableSlots(availabilities);

        for (AvailabilityDto.TimeSlot slot : commonSlots) {
            long slotDurationMillis = slot.end().toInstant().toEpochMilli() - slot.start().toInstant().toEpochMilli();
            
            if (slotDurationMillis >= durationMillis) {
                ZonedDateTime suggestedStart = slot.start();
                ZonedDateTime suggestedEnd = suggestedStart.plusMinutes(request.durationMinutes());

                // Create participant availability info with timezone-aware formatting
                List<SchedulingSuggestion.UserAvailability> participants = availabilities.stream()
                        .map(availability -> {
                            String localTime = formatTimeInUserTimezone(suggestedStart, availability.timezone());
                            return SchedulingSuggestion.UserAvailability.builder()
                                    .username(availability.username())
                                    .timezone(availability.timezone())
                                    .localTime(localTime)
                                    .isAvailable(true)
                                    .build();
                        })
                        .collect(Collectors.toList());

                suggestions.add(SchedulingSuggestion.builder()
                        .suggestedStart(suggestedStart)
                        .suggestedEnd(suggestedEnd)
                        .participants(participants)
                        .description(String.format("Available slot for %d minutes", request.durationMinutes()))
                        .build());
            }
        }

        // Sort suggestions by start time and limit to top 10
        return suggestions.stream()
                .sorted(Comparator.comparing(SchedulingSuggestion::suggestedStart))
                .limit(10)
                .collect(Collectors.toList());
    }

    private List<AvailabilityDto.TimeSlot> findCommonAvailableSlots(List<AvailabilityDto> availabilities) {
        if (availabilities.isEmpty()) return new ArrayList<>();
        
        // Start with the first user's available slots
        List<AvailabilityDto.TimeSlot> commonSlots = new ArrayList<>(availabilities.get(0).availableSlots());
        
        // For each subsequent user, find the intersection
        for (int i = 1; i < availabilities.size(); i++) {
            commonSlots = intersectAvailableSlots(commonSlots, availabilities.get(i).availableSlots());
        }
        
        return commonSlots;
    }

    private List<AvailabilityDto.TimeSlot> intersectAvailableSlots(
            List<AvailabilityDto.TimeSlot> slots1, List<AvailabilityDto.TimeSlot> slots2) {
        
        List<AvailabilityDto.TimeSlot> intersection = new ArrayList<>();
        
        for (AvailabilityDto.TimeSlot slot1 : slots1) {
            for (AvailabilityDto.TimeSlot slot2 : slots2) {
                // Find overlap between slot1 and slot2
                ZonedDateTime overlapStart = slot1.start().isAfter(slot2.start()) ? slot1.start() : slot2.start();
                ZonedDateTime overlapEnd = slot1.end().isBefore(slot2.end()) ? slot1.end() : slot2.end();
                
                if (overlapStart.isBefore(overlapEnd)) {
                    intersection.add(AvailabilityDto.TimeSlot.builder()
                            .start(overlapStart)
                            .end(overlapEnd)
                            .build());
                }
            }
        }
        
        return intersection;
    }

    private String formatTimeInUserTimezone(ZonedDateTime time, String timezone) {
        if (timezone == null) timezone = "UTC";
        
        try {
            ZoneId userZone = ZoneId.of(timezone);
            ZonedDateTime localTime = time.withZoneSameInstant(userZone);
            return localTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm z"));
        } catch (Exception e) {
            // Fallback to UTC if timezone conversion fails
            return time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'"));
        }
    }

    private boolean hasCalendarAccess(User requestingUser, User targetUser) {
        if (requestingUser.equals(targetUser)) {
            return true; // User always has access to their own calendar
        }
        
        // Check if targetUser has shared their calendar with requestingUser
        Optional<CalendarShare> share = shareRepo.findAcceptedShareBetweenUsers(targetUser, requestingUser);
        return share.isPresent();
    }
} 