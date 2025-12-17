package com.example.calenderservice.service;

import com.example.calenderservice.Dto.TagDto;
import com.example.calenderservice.entity.Tag;
import com.example.calenderservice.entity.User;
import com.example.calenderservice.Mapper.TagMapper;
import com.example.calenderservice.repository.TagRepository;
import com.example.calenderservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import java.util.Collections;
import java.util.List;
import jakarta.persistence.EntityNotFoundException;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

    @Mock
    private TagRepository tagRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TagMapper tagMapper;

    @InjectMocks
    private TagService tagService;

    private User testUser;
    private TagDto tagDto;
    private Tag tag;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setEmail("testuser@example.com");

        tagDto = new TagDto(1L, "Test Tag", "#FFFFFF");
        tag = new Tag(1L, "Test Tag", "#FFFFFF", testUser);

        Authentication authentication = mock(Authentication.class);
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(securityContext);
        when(authentication.getName()).thenReturn("testuser");
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
    }

    @Test
    void createTag_ShouldReturnTagDto() {
        // Arrange
        when(tagMapper.toEntity(any(TagDto.class))).thenReturn(tag);
        when(tagRepository.save(any(Tag.class))).thenReturn(tag);
        when(tagMapper.toDto(any(Tag.class))).thenReturn(tagDto);

        // Act
        TagDto createdTag = tagService.create(tagDto);

        // Assert
        assertEquals(tagDto.name(), createdTag.name());
        assertEquals(tagDto.color(), createdTag.color());
    }

    @Test
    void create_WhenTagExists_ShouldThrowException() {
        // Arrange
        when(tagRepository.existsByNameAndUser(tagDto.name(), testUser)).thenReturn(true);

        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> tagService.create(tagDto));
    }

    @Test
    void list_ShouldReturnAllTagDtosForUser() {
        // Arrange
        when(tagRepository.findAllByUser(testUser)).thenReturn(Collections.singletonList(tag));
        when(tagMapper.toDto(any(Tag.class))).thenReturn(tagDto);

        // Act
        List<TagDto> result = tagService.list();

        // Assert
        assertEquals(1, result.size());
        assertEquals(tagDto.name(), result.get(0).name());
        verify(tagRepository).findAllByUser(testUser);
    }

    @Test
    void update_WhenTagExists_ShouldUpdateAndReturnTagDto() {
        // Arrange
        TagDto updatedDto = new TagDto(1L, "Updated Name", "#000000");
        when(tagRepository.findByIdAndUser(1L, testUser)).thenReturn(Optional.of(tag));
        when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(tagMapper.toDto(any(Tag.class))).thenReturn(updatedDto);

        // Act
        TagDto result = tagService.update(1L, updatedDto);

        // Assert
        assertEquals("Updated Name", result.name());
        assertEquals("#000000", result.color());
        verify(tagRepository).save(tag);
    }

    @Test
    void update_WhenTagDoesNotExist_ShouldThrowException() {
        // Arrange
        TagDto updatedDto = new TagDto(1L, "Updated Name", "#000000");
        when(tagRepository.findByIdAndUser(1L, testUser)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(EntityNotFoundException.class, () -> tagService.update(1L, updatedDto));
    }

    @Test
    void delete_WhenTagExists_ShouldCallDelete() {
        // Arrange
        when(tagRepository.findByIdAndUser(1L, testUser)).thenReturn(Optional.of(tag));

        // Act
        tagService.delete(1L);

        // Assert
        verify(tagRepository).delete(tag);
    }

    @Test
    void delete_WhenTagDoesNotExist_ShouldThrowException() {
        // Arrange
        when(tagRepository.findByIdAndUser(1L, testUser)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(EntityNotFoundException.class, () -> tagService.delete(1L));
    }
}