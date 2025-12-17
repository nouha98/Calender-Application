package com.example.calenderservice.controller;

import com.example.calenderservice.Dto.EventDto;
import com.example.calenderservice.entity.PermissionRole;
import com.example.calenderservice.service.EventService;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/events")
public class EventShareController {

    private final EventService service;

    /** Generate share link for event */
    @PostMapping("/{id}/share")
    public ResponseEntity<String> createShareLink(@PathVariable Long id, @RequestHeader("Origin") String origin) {
        // origin header gives frontend base; fallback to http://localhost:8080
        String base = origin != null ? origin.replaceFirst("/+$", "") : "http://localhost:8080";
        String link = service.generateShareLink(id, base);
        return ResponseEntity.ok(link);
    }

    /** Invite user to collaborate */
    public record InviteRequest(@NotBlank String username, PermissionRole role) {}

    @PostMapping("/{id}/invite")
    public ResponseEntity<Void> invite(@PathVariable Long id, @RequestBody InviteRequest req) {
        service.inviteUser(id, req.username(), req.role());
        return ResponseEntity.ok().build();
    }

    /** Access event via share token */
    @GetMapping("/shared/{token}")
    public ResponseEntity<EventDto> getShared(@PathVariable String token) {
        return ResponseEntity.ok(service.getByShareToken(token));
    }
} 