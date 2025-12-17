package com.example.calenderservice.controller;

import com.example.calender.model.EventBase;
import com.example.calenderservice.Dto.EventDto;
// import com.example.calenderservice.entity.Tag; // will be used after OpenAPI update
// import com.example.calenderservice.Dto.TagDto;
import com.example.calenderservice.Mapper.EventMapper;
import com.example.calenderservice.service.EventService;
import jakarta.validation.Valid;
import java.time.ZonedDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
public class EventsController {

    private final EventService service;
    private final EventMapper mapper;

    // ---------- Helpers ----------
    private EventDto toDto(EventBase base, Long tagId, String createdBy) {
        return EventDto.builder()
                .title(base.getTitle())
                .description(base.getDescription())
                .location(base.getLocation())
                .startTime(base.getStartTime())
                .endTime(base.getEndTime())
                // TODO regenerate OpenAPI models with Tag support – for now we pass null
                .tag(tagId != null ? new com.example.calenderservice.Dto.TagDto(tagId, null, null) : null)
                .recurrence(base.getRecurrence() != null ? com.example.calenderservice.entity.RecurrenceRule.valueOf(base.getRecurrence().name()) : com.example.calenderservice.entity.RecurrenceRule.NONE)
                .recurrenceEnd(base.getRecurrenceEnd())
                .masterId(null)
                .createdBy(createdBy)
                .build();
    }

    // ---------- CRUD endpoints ----------

    @PostMapping
    public ResponseEntity<EventDto> createEvent(@Valid @RequestBody EventBase body,
                                                @RequestParam(required = false) Long tagId,
                                                java.security.Principal principal) {
        var saved = service.create(toDto(body, tagId, principal.getName()));
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<EventDto> updateEvent(
            @PathVariable Long id,
            @Valid @RequestBody EventBase body,
            @RequestParam(defaultValue = "single") String scope,
            @RequestParam(required = false) ZonedDateTime originalDate,
            @RequestParam(required = false) Long tagId,
            java.security.Principal principal) {
        var updated = service.update(id, toDto(body, tagId, principal.getName()), scope, originalDate);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvent(
            @PathVariable Long id,
            @RequestParam(defaultValue = "single") String scope,
            @RequestParam(required = false) ZonedDateTime date) {

        if ("future".equals(scope) && date == null) {
            throw new IllegalArgumentException("'date' query parameter is required when scope=future");
        }

        service.delete(id, scope, date);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventDto> getEventById(@PathVariable Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @GetMapping
    public ResponseEntity<List<EventDto>> getAllEvents(
            @RequestParam(required = false) ZonedDateTime start,
            // @RequestParam(required = false) ZonedDateTime end) {
            @RequestParam(required = false) ZonedDateTime end,
            @RequestParam(required = false) String recurrence) {
                
        // default range if none provided
        ZonedDateTime from = start != null ? start : ZonedDateTime.now().minusYears(10);
        ZonedDateTime to   = end   != null ? end   : ZonedDateTime.now().plusYears(10);

        // var list = service.list(from, to);
        List<EventDto> list;
        
        if (recurrence != null && !recurrence.equals("all")) {
            if (recurrence.equals("recurring")) {
                list = service.listByRecurrenceType(from, to, true);
            } else {
                list = service.listByRecurrence(from, to, recurrence);
            }
        } else {
            list = service.list(from, to);
        }
        return ResponseEntity.ok(list);
    }
}