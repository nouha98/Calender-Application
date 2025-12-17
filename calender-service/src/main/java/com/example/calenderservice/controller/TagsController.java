package com.example.calenderservice.controller;

import com.example.calenderservice.Dto.TagDto;
import com.example.calenderservice.service.TagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController @RequiredArgsConstructor
@RequestMapping("/tags")
public class TagsController {

    private final TagService service;

    @PostMapping
    public ResponseEntity<TagDto> create(@Valid @RequestBody TagDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(dto));
    }

    @GetMapping
    public List<TagDto> list() { return service.list(); }

    @GetMapping("/{id}")
    public TagDto getTagById(@PathVariable Long id) {
        return service.getTagById(id);
    }

    @PutMapping("/{id}")
    public TagDto update(@PathVariable Long id, @Valid @RequestBody TagDto dto) {
        return service.update(id,dto);
    }

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }
}