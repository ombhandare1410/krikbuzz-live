package com.krikbuzz.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
    @NotBlank(message = "Message text cannot be empty")
    @Size(max = 400, message = "Message cannot exceed 400 characters")
    String text
) {}
