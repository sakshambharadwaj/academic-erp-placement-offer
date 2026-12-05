package com.example.backend.dto;

public record CurrentAccountResponse(
    String email, String role, boolean hasLocalPassword, boolean canCreatePlacement) {}
