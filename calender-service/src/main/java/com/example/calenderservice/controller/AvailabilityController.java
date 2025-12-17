package com.example.calenderservice.controller;

import com.example.calenderservice.Dto.*;
import com.example.calenderservice.service.AvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/availability")
@RequiredArgsConstructor
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    @PostMapping("/check")
    public ResponseEntity<List<AvailabilityDto>> checkAvailability(@Valid @RequestBody AvailabilityRequest request) {
        List<AvailabilityDto> availability = availabilityService.getAvailability(request);
        return ResponseEntity.ok(availability);
    }

    @PostMapping("/suggestions")
    public ResponseEntity<List<SchedulingSuggestion>> getSchedulingSuggestions(@Valid @RequestBody AvailabilityRequest request) {
        List<SchedulingSuggestion> suggestions = availabilityService.getSchedulingSuggestions(request);
        return ResponseEntity.ok(suggestions);
    }
} 