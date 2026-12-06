package com.neuroforge.milestone2.auth.dto;

import com.neuroforge.milestone2.user.dto.UserResponse;

public record AuthResponse(String token, UserResponse user) {
}
