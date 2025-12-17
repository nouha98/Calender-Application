package com.example.calenderservice.Dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record TagDto(
        Long id,
        @NotBlank(message = "Tag name is required")
        String name,
        @NotBlank(message = "Color is required")
        @Pattern(regexp = "^#([a-fA-F0-9]{6}|[a-fA-F0-9]{3})$", message = "Color must be a valid hex color (e.g., #ff0000 or #f00)")
        String color
) {
    @JsonCreator
    public TagDto(
            @JsonProperty("id")    Long id,
            @JsonProperty("name")  String name,
            @JsonProperty("color") String color
    ) {
        this.id = id;
        this.name = name;
        this.color = color;
    }
}
