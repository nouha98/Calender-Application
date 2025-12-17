package com.example.calenderservice.service;

import com.example.calenderservice.Dto.TagDto;
import com.example.calenderservice.Mapper.TagMapper;
import com.example.calenderservice.entity.Tag;
import com.example.calenderservice.repository.TagRepository;
import com.example.calenderservice.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagRepository tagRepo;
    private final TagMapper mapper;
    private final UserRepository userRepo;

    private com.example.calenderservice.entity.User me() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepo.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User"));
    }

    public TagDto create(TagDto dto) {
        var user = me();
        if (tagRepo.existsByNameAndUser(dto.name(), user)) {
            throw new IllegalArgumentException("Duplicate tag name");
        }
        // MapStruct should copy fields, but to be absolutely sure we set them here as well
        Tag t = mapper.toEntity(dto);
        t.setName(dto.name());          // guard against any mapping issues
        t.setColor(dto.color());        // avoids NULL constraint violation
        t.setUser(user);
        return mapper.toDto(tagRepo.save(t));
    }

    public List<TagDto> list() {
        return tagRepo.findAllByUser(me()).stream().map(mapper::toDto).toList();
    }

    public TagDto getTagById(Long id) {
        return tagRepo.findByIdAndUser(id, me())
                .map(mapper::toDto)
                .orElseThrow(() -> new EntityNotFoundException("Tag"));
    }

    public TagDto update(Long id, TagDto dto) {
        Tag tag = tagRepo.findByIdAndUser(id, me())
                         .orElseThrow(() -> new EntityNotFoundException("Tag"));
        tag.setName(dto.name());
        tag.setColor(dto.color());
        return mapper.toDto(tagRepo.save(tag));
    }

    public void delete(Long id) {
        Tag tag = tagRepo.findByIdAndUser(id, me())
                         .orElseThrow(() -> new EntityNotFoundException("Tag"));
        tagRepo.delete(tag);
    }
}