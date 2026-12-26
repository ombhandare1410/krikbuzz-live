package com.krikbuzz.security;

import com.krikbuzz.model.Role;

public record AuthenticatedUser(
    String userId,
    String email,
    String name,
    Role role
) {}
