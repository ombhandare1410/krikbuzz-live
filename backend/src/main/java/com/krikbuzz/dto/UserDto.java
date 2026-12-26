package com.krikbuzz.dto;

public record UserDto(
    String id,
    String email,
    String name,
    String role
) {}
