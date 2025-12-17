// EventService.java
package com.example.calenderservice.service;

import com.example.calenderservice.Dto.EventDto;
import com.example.calenderservice.Mapper.EventMapper;
import com.example.calenderservice.repository.EventRepository;
import com.example.calenderservice.entity.RecurrenceRule;
import jakarta.persistence.EntityNotFoundException;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import com.example.calenderservice.entity.Tag;
import com.example.calenderservice.repository.TagRepository;
import com.example.calenderservice.repository.UserRepository;
import com.example.calenderservice.util.TimeUtil;
import java.time.ZoneId;
import java.time.ZoneOffset;
import com.example.calenderservice.entity.CalendarShare;
import com.example.calenderservice.repository.CalendarShareRepository;
import com.example.calenderservice.entity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Optional;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class EventService {

    private static final Logger log = LoggerFactory.getLogger(EventService.class);

    private final EventRepository repo;
    private final EventMapper mapper;
    private final TagRepository tagRepo;
    private final UserRepository userRepo;
    private final com.example.calenderservice.repository.EventCollaboratorRepository collabRepo;
    private final CalendarShareRepository shareRepo;

    private com.example.calenderservice.entity.User me() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepo.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User"));
    }

    public EventDto create(EventDto dto) {
        var entity = mapper.toEntity(dto);

        // MapStruct/Lombok interaction sometimes leaves fields null 
        entity.setTitle(dto.title());
        entity.setDescription(dto.description());
        entity.setStartTime(dto.startTime());
        entity.setEndTime(dto.endTime());
        entity.setRecurrence(dto.recurrence());
        entity.setRecurrenceEnd(dto.recurrenceEnd());
        entity.setLocation(dto.location()); // Set location

        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        entity.setCreatedBy(username);
        var user = me();
        Tag tag = null;
        if (dto.tag() != null) {
            tag = tagRepo.findByIdAndUser(dto.tag().id(), user)
                         .orElseThrow(() -> new IllegalArgumentException("Invalid tag"));
        }
        entity.setTag(tag);

        var savedEvent = repo.save(entity);
        return toDtoForUser(savedEvent);
    }

    public EventDto update(Long id, EventDto dto, String scope, ZonedDateTime originalDate) {
        var master = repo.findById(id)
                         .orElseThrow(() -> new EntityNotFoundException("Event"));
        if(!canEdit(master)) {
            throw new AccessDeniedException("Not owner");
        }

        // If the event itself is not recurring, simply update it in place
        if (master.getRecurrence() == RecurrenceRule.NONE) {
            master.setTitle(dto.title());
            master.setDescription(dto.description());
            master.setLocation(dto.location());  // Add location update
            master.setStartTime(dto.startTime());
            master.setEndTime(dto.endTime());

            Tag newTag = null;
            if (dto.tag() != null) {
                newTag = tagRepo.findByIdAndUser(dto.tag().id(), me())
                                .orElseThrow(() -> new IllegalArgumentException("Invalid tag"));
            }
            master.setTag(newTag);

            master.setRecurrence(dto.recurrence());
            master.setRecurrenceEnd(dto.recurrenceEnd());
            var savedEvent = repo.save(master);
            return toDtoForUser(savedEvent);
        }

        // ---------- Existing logic for recurring events ----------
        if ("future".equals(scope)) {
            // update master to end before this event
            master.setRecurrenceEnd(dto.startTime().minusDays(1));
            repo.save(master);

            // create new event for future occurrences
            var newEvent = mapper.toEntity(dto);
            newEvent.setCreatedBy(master.getCreatedBy());
            var savedNewEvent = repo.save(newEvent);
            return toDtoForUser(savedNewEvent);
        } else { // single occurrence within a series (override)
            // Create a new standalone event for the edited instance
            var newEvent = mapper.toEntity(dto);
            newEvent.setRecurrence(RecurrenceRule.NONE);
            newEvent.setMasterId(id); // Set masterId to link to the recurring series
            newEvent.setCreatedBy(master.getCreatedBy());
            repo.save(newEvent);

            // Mark this date as an exception in the master event
            if (originalDate == null) {
                 throw new IllegalArgumentException("'originalDate' is required when editing a single instance of a recurring event.");
            }
            String originalOccurrenceStartTimeStr = originalDate.toInstant().toString();
            String exceptions = master.getDescription(); // Assuming description is used for EXDATEs
            if (exceptions == null) {
                exceptions = "";
            }
            // Add EXDATE if not already present to avoid duplicates
            if (!exceptions.contains("EXDATE:" + originalOccurrenceStartTimeStr)) {
                exceptions += "EXDATE:" + originalOccurrenceStartTimeStr + "\n";
                master.setDescription(exceptions);
                repo.save(master);
            }
            return toDtoForUser(newEvent);
        }
    }

    public void delete(Long id, String scope, ZonedDateTime date) {
        var entity = repo.findById(id)
                         .orElseThrow(() -> new EntityNotFoundException("Event"));
        if(!canEdit(entity)) {
            throw new AccessDeniedException("Not owner");
        }

        if ("future".equals(scope)) {
            entity.setRecurrenceEnd(date.minusDays(1));
            repo.save(entity);
        } else { // single occurrence
            if (entity.getRecurrence() == RecurrenceRule.NONE) {
                repo.delete(entity);
            } else {
                // If the entity is a master recurring event and we want to delete a single occurrence,
                // mark that specific date as an exception (EXDATE).
                if (date == null) {
                    throw new IllegalArgumentException("'date' query parameter is required when scope=single for recurring events");
                }
                String deletedOccurrenceTimeStr = date.toInstant().toString();

                String exceptions = entity.getDescription(); // Assuming description for EXDATEs
                if (exceptions == null) {
                    exceptions = "";
                }
                // Add EXDATE if not already present
                if (!exceptions.contains("EXDATE:" + deletedOccurrenceTimeStr)) {
                    exceptions += "EXDATE:" + deletedOccurrenceTimeStr + "\n";
                    entity.setDescription(exceptions);
                    repo.save(entity);
                }
            }
        }
    }

    public EventDto get(Long id) {
        var e = repo.findById(id).orElseThrow(() -> new EntityNotFoundException("Event"));
        if(!canView(e)) throw new AccessDeniedException("Not allowed");
        return toDtoForUser(e);
    }

    public List<EventDto> list(ZonedDateTime start, ZonedDateTime end) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        var allRelevantEvents = repo.findForUserOrCollaboratorOrSharedCalendars(username, start, end);

        List<com.example.calenderservice.entity.Event> masterEvents = allRelevantEvents.stream()
                .filter(e -> e.getMasterId() == null) // Master events have masterId == null
                .toList();

        List<com.example.calenderservice.entity.Event> exceptionEvents = allRelevantEvents.stream()
                .filter(e -> e.getMasterId() != null) // Exception/override events have masterId != null
                .toList();

        List<com.example.calenderservice.entity.Event> expandedAndFilteredEvents = new java.util.ArrayList<>();

        // 1. Expand recurring master events, filtering out EXDATEs
        for (com.example.calenderservice.entity.Event master : masterEvents) {
            if (master.getRecurrence() != RecurrenceRule.NONE) {
                Set<java.time.Instant> excludedInstants = new HashSet<>();
                // Parse EXDATEs from description
                String description = master.getDescription();
                if (description != null && description.contains("EXDATE:")) {
                    Pattern pattern = Pattern.compile("EXDATE:(\\S+)");
                    Matcher matcher = pattern.matcher(description);
                    while (matcher.find()) {
                        try {
                            excludedInstants.add(java.time.Instant.parse(matcher.group(1)));
                        } catch (Exception e) {
                            log.warn("Failed to parse EXDATE: {}", matcher.group(1));
                        }
                    }
                }

                List<com.example.calenderservice.entity.Event> occurrences = generateRecurrenceInstances(master, start, end);
                for (com.example.calenderservice.entity.Event occurrence : occurrences) {
                    if (!excludedInstants.contains(occurrence.getStartTime().toInstant())) {
                        expandedAndFilteredEvents.add(occurrence);
                    }
                }
            } else {
                expandedAndFilteredEvents.add(master);
            }
        }

        // 2. Add exception events (these override or add to the recurring series)
        expandedAndFilteredEvents.addAll(exceptionEvents);

        return expandedAndFilteredEvents.stream()
                .map(e -> toEventDtoWithSharedCalendarInfo(e, username))
                .toList();
    }

    private EventDto toEventDtoWithSharedCalendarInfo(com.example.calenderservice.entity.Event event, String currentUsername) {
        EventDto baseDto = mapper.toDto(event);
        
        // Determine if this is from a shared calendar
        boolean isFromSharedCalendar = !event.getCreatedBy().equals(currentUsername);
        String ownerUsername = event.getCreatedBy();
        String sharedCalendarColor = null;
        
        if (isFromSharedCalendar) {
            // Get the color for this shared calendar
            try {
                User currentUser = userRepo.findByUsername(currentUsername)
                    .orElseThrow(() -> new EntityNotFoundException("User not found"));
                User owner = userRepo.findByUsername(ownerUsername)
                    .orElse(null);
                
                if (owner != null) {
                    Optional<CalendarShare> share = shareRepo.findAcceptedShareBetweenUsers(owner, currentUser);
                    sharedCalendarColor = share.map(CalendarShare::getColor).orElse("#6c757d");
                }
            } catch (Exception e) {
                log.warn("Failed to get shared calendar color for event {}: {}", event.getId(), e.getMessage());
                sharedCalendarColor = "#6c757d"; // Default gray
            }
        }
        
        return baseDto.toBuilder()
                .ownerUsername(ownerUsername)
                .isFromSharedCalendar(isFromSharedCalendar)
                .sharedCalendarColor(sharedCalendarColor)
                .build();
    }

    private List<com.example.calenderservice.entity.Event> generateRecurrenceInstances(
            com.example.calenderservice.entity.Event master, ZonedDateTime start, ZonedDateTime end) {
        List<com.example.calenderservice.entity.Event> instances = new ArrayList<>();
        
        var cur = master.getStartTime();
        var duration = java.time.Duration.between(master.getStartTime(), master.getEndTime());
        
        while (!cur.isAfter(end)) {
            // Check if the current occurrence falls within the query range and recurrence end
            if (!cur.plus(duration).isBefore(start) &&
                (master.getRecurrenceEnd() == null || !cur.isAfter(master.getRecurrenceEnd()))) {
                
                var copy = new com.example.calenderservice.entity.Event();
                copy.setId(null); // Set ID to null for expanded occurrences to ensure unique IDs in frontend
                copy.setMasterId(master.getId());
                copy.setTitle(master.getTitle());
                copy.setDescription(master.getDescription());
                copy.setTag(master.getTag());
                copy.setRecurrence(master.getRecurrence());
                copy.setRecurrenceEnd(master.getRecurrenceEnd());
                copy.setCreatedBy(master.getCreatedBy());
                copy.setStartTime(cur);
                copy.setEndTime(cur.plus(duration));
                copy.setLocation(master.getLocation());
                copy.setShareToken(master.getShareToken());
                instances.add(copy);
            }
            cur = next(cur, master.getRecurrence());
        }
        
        return instances;
    }

    public List<EventDto> listByRecurrence(ZonedDateTime start, ZonedDateTime end, String recurrenceType) {
        RecurrenceRule recurrenceRule;
        try {
            recurrenceRule = RecurrenceRule.valueOf(recurrenceType.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid recurrence type: " + recurrenceType);
        }

        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        var allRelevantEvents = repo.findForUserOrCollaborator(username, start, end);

        List<com.example.calenderservice.entity.Event> filteredEvents = allRelevantEvents.stream()
                .filter(e -> e.getRecurrence() == recurrenceRule)
                .toList();

        return processFilteredEvents(filteredEvents, start, end);
    }

    public List<EventDto> listByRecurrenceType(ZonedDateTime start, ZonedDateTime end, boolean isRecurring) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        var allRelevantEvents = repo.findForUserOrCollaborator(username, start, end);

        List<com.example.calenderservice.entity.Event> filteredEvents;
        if (isRecurring) {
            filteredEvents = allRelevantEvents.stream()
                    .filter(e -> e.getRecurrence() != RecurrenceRule.NONE)
                    .toList();
        } else {
            filteredEvents = allRelevantEvents.stream()
                    .filter(e -> e.getRecurrence() == RecurrenceRule.NONE)
                    .toList();
        }

        return processFilteredEvents(filteredEvents, start, end);
    }

    private List<EventDto> processFilteredEvents(List<com.example.calenderservice.entity.Event> events, ZonedDateTime start, ZonedDateTime end) {
        List<com.example.calenderservice.entity.Event> masterEvents = events.stream()
                .filter(e -> e.getMasterId() == null) // Master events have masterId == null
                .toList();

        List<com.example.calenderservice.entity.Event> exceptionEvents = events.stream()
                .filter(e -> e.getMasterId() != null) // Exception/override events have masterId != null
                .toList();

        List<com.example.calenderservice.entity.Event> expandedAndFilteredEvents = new java.util.ArrayList<>();

        for (com.example.calenderservice.entity.Event master : masterEvents) {
            if (master.getRecurrence() != RecurrenceRule.NONE) {
                Set<java.time.Instant> excludedInstants = new HashSet<>();
                String description = master.getDescription();
                if (description != null && description.contains("EXDATE:")) {
                    Pattern pattern = Pattern.compile("EXDATE:(\\S+)");
                    Matcher matcher = pattern.matcher(description);
                    while (matcher.find()) {
                        try {
                            excludedInstants.add(java.time.Instant.parse(matcher.group(1)));
                        } catch (java.time.format.DateTimeParseException e) {
                            System.err.println("Failed to parse EXDATE instant: " + matcher.group(1) + " for event ID: " + master.getId());
                        }
                    }
                }

                var cur = master.getStartTime();
                var duration = java.time.Duration.between(master.getStartTime(), master.getEndTime());
                while (!cur.isAfter(end)) {
                    // Check if the current occurrence falls within the query range and recurrence end
                    if (!cur.plus(duration).isBefore(start) &&
                        (master.getRecurrenceEnd() == null || !cur.isAfter(master.getRecurrenceEnd()))) {
                        
                        if (!excludedInstants.contains(cur.toInstant())) {
                            var copy = new com.example.calenderservice.entity.Event();
                            copy.setId(null); // Set ID to null for expanded occurrences to ensure unique IDs in frontend
                            copy.setMasterId(master.getId());
                            copy.setTitle(master.getTitle());
                            copy.setDescription(master.getDescription());
                            copy.setTag(master.getTag());
                            copy.setRecurrence(master.getRecurrence());
                            copy.setRecurrenceEnd(master.getRecurrenceEnd());
                            copy.setCreatedBy(master.getCreatedBy());
                            copy.setStartTime(cur);
                            copy.setEndTime(cur.plus(duration));
                            expandedAndFilteredEvents.add(copy);
                        }
                    }
                    cur = next(cur, master.getRecurrence());
                }
            } else {
                if (master.getStartTime().isBefore(end) && master.getEndTime().isAfter(start)) {
                     expandedAndFilteredEvents.add(master);
                }
            }
        }

        for (com.example.calenderservice.entity.Event exceptionEvent : exceptionEvents) {
            if (exceptionEvent.getStartTime().isBefore(end) && exceptionEvent.getEndTime().isAfter(start)) {
                expandedAndFilteredEvents.add(exceptionEvent);
            }
        }

        return expandedAndFilteredEvents.stream()
                .map(this::toDtoForUser)
                .toList();
    }

    // ---------- Recurrence expansion helpers ----------
    private List<com.example.calenderservice.entity.Event> expand(com.example.calenderservice.entity.Event e,
                                                                  ZonedDateTime from,
                                                                  ZonedDateTime to) {
        if (e.getRecurrence() == RecurrenceRule.NONE) return List.of(e);

        List<com.example.calenderservice.entity.Event> list = new java.util.ArrayList<>();
        var cur = e.getStartTime();
        var duration = java.time.Duration.between(e.getStartTime(), e.getEndTime());
        while (!cur.isAfter(to)) {
            if (!cur.plus(duration).isBefore(from) && (e.getRecurrenceEnd()==null || !cur.isAfter(e.getRecurrenceEnd()))) {
                var copy = new com.example.calenderservice.entity.Event();
                copy.setId(e.getId()); // keep master id for reference
                copy.setMasterId(e.getId());
                copy.setTitle(e.getTitle());
                copy.setDescription(e.getDescription());
                copy.setLocation(e.getLocation());
                copy.setTag(e.getTag());
                copy.setRecurrence(e.getRecurrence());
                copy.setRecurrenceEnd(e.getRecurrenceEnd());
                copy.setCreatedBy(e.getCreatedBy());
                copy.setStartTime(cur);
                copy.setEndTime(cur.plus(duration));
                list.add(copy);
            }
            cur = next(cur, e.getRecurrence());
        }
        return list;
    }

    private ZonedDateTime next(ZonedDateTime z, RecurrenceRule rule) {
        return switch (rule) {
            case DAILY -> z.plusDays(1);
            case WEEKLY -> z.plusWeeks(1);
            case MONTHLY -> z.plusMonths(1);
            case NONE -> z; // shouldn't happen for recurring rules
        };
    }

    // ---------- Sharing ----------
    public String generateShareLink(Long eventId, String baseUrl) {
        var event = repo.findById(eventId)
                        .orElseThrow(() -> new EntityNotFoundException("Event"));
        if(!canEdit(event)) throw new AccessDeniedException("Not owner");
        if(event.getShareToken() == null) {
            event.setShareToken(java.util.UUID.randomUUID().toString());
            repo.save(event);
        }
        return baseUrl + "/events/shared/" + event.getShareToken();
    }

    public void inviteUser(Long eventId, String username, com.example.calenderservice.entity.PermissionRole role) {
        var event = repo.findById(eventId).orElseThrow(() -> new EntityNotFoundException("Event"));
        if(!canEdit(event)) throw new AccessDeniedException("Not owner");
        var user = userRepo.findByUsername(username).orElseThrow(() -> new EntityNotFoundException("User"));
        if(collabRepo.existsByEventIdAndUserUsername(eventId, username)) return; // already invited
        var ec = new com.example.calenderservice.entity.EventCollaborator();
        ec.setEvent(event);
        ec.setUser(user);
        ec.setRole(role);
        collabRepo.save(ec);
    }

    public EventDto getByShareToken(String token) {
        var event = repo.findByShareToken(token)
                .orElseThrow(() -> new EntityNotFoundException("Event with provided token not found"));
        // Authenticated user check already by Security
        var username = SecurityContextHolder.getContext().getAuthentication().getName();
        if(!event.getCreatedBy().equals(username) &&
           !collabRepo.existsByEventIdAndUserUsername(event.getId(), username)) {
            throw new AccessDeniedException("Not allowed");
        }
        return toDtoForUser(event);
    }

    private boolean canEdit(com.example.calenderservice.entity.Event e) {
        String user = SecurityContextHolder.getContext().getAuthentication().getName();
        if(e.getCreatedBy().equals(user)) return true;
        return collabRepo.existsByEventIdAndUserUsernameAndRole(e.getId(), user, com.example.calenderservice.entity.PermissionRole.EDITOR);
    }

    private boolean canView(com.example.calenderservice.entity.Event e) {
        String user = SecurityContextHolder.getContext().getAuthentication().getName();
        if(e.getCreatedBy().equals(user)) return true;
        return collabRepo.existsByEventIdAndUserUsername(e.getId(), user);
    }

    /**
     * Always normalize event times to UTC before sending them to the client.
     * This ensures consistency, and the frontend is responsible for displaying
     * the event in the user's preferred timezone.
     */
    private EventDto toDtoForUser(com.example.calenderservice.entity.Event e) {
        var dto = mapper.toDto(e);

        // Ensure all times are returned as UTC.
        ZonedDateTime utcStart = dto.startTime() != null ? dto.startTime().withZoneSameInstant(ZoneOffset.UTC) : null;
        ZonedDateTime utcEnd = dto.endTime() != null ? dto.endTime().withZoneSameInstant(ZoneOffset.UTC) : null;
        ZonedDateTime utcRecurrenceEnd = dto.recurrenceEnd() != null ? dto.recurrenceEnd().withZoneSameInstant(ZoneOffset.UTC) : null;

        return dto.toBuilder()
            .startTime(utcStart)
            .endTime(utcEnd)
            .recurrenceEnd(utcRecurrenceEnd)
            .build();
    }
}