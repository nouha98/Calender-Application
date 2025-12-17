package com.example.calenderservice.controller;

import com.example.calenderservice.Dto.*;
import com.example.calenderservice.service.CalendarShareService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/calendar/shares")
@RequiredArgsConstructor
public class CalendarShareController {

    private final CalendarShareService shareService;

    @PostMapping
    public ResponseEntity<CalendarShareDto> shareCalendar(@Valid @RequestBody ShareCalendarRequest request) {
        CalendarShareDto share = shareService.shareCalendar(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(share);
    }

    @PostMapping("/accept/{token}")
    public ResponseEntity<CalendarShareDto> acceptInvite(@PathVariable String token) {
        CalendarShareDto share = shareService.acceptInvite(token);
        return ResponseEntity.ok(share);
    }

    @PostMapping("/decline/{token}")
    public ResponseEntity<Void> declineInvite(@PathVariable String token) {
        shareService.declineInvite(token);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{shareId}")
    public ResponseEntity<Void> revokeShare(@PathVariable Long shareId) {
        shareService.revokeShare(shareId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/my")
    public ResponseEntity<List<CalendarShareDto>> getMyShares() {
        List<CalendarShareDto> shares = shareService.getMyShares();
        return ResponseEntity.ok(shares);
    }

    @GetMapping("/shared-with-me")
    public ResponseEntity<List<CalendarShareDto>> getSharedWithMe() {
        List<CalendarShareDto> shares = shareService.getSharedWithMe();
        return ResponseEntity.ok(shares);
    }

    @GetMapping("/pending-invites")
    public ResponseEntity<List<CalendarShareDto>> getPendingInvites() {
        List<CalendarShareDto> invites = shareService.getPendingInvites();
        return ResponseEntity.ok(invites);
    }
} 