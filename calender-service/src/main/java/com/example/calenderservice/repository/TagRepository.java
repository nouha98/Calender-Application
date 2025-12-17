package com.example.calenderservice.repository;

import com.example.calenderservice.entity.Tag;
import com.example.calenderservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TagRepository extends JpaRepository<Tag, Long> {
    boolean existsByNameAndUser(String name, User user);
    Optional<Tag> findByIdAndUser(Long id, User user);
    List<Tag> findAllByUser(User user);
}