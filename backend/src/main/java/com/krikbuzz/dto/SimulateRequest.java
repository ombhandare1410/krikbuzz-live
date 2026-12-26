package com.krikbuzz.dto;

public record SimulateRequest(String action) {
    public String normalizedAction() {
        return (action == null || action.isBlank()) ? "ball" : action.trim().toLowerCase();
    }
}
