package com.sukiri.pos.dto.response;

public record SessionResponse(String accessToken, UserResponse user) {
}
