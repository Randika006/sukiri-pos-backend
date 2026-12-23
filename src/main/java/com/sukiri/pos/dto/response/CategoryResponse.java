package com.sukiri.pos.dto.response;

public record CategoryResponse(Long id, String name, int sortOrder, boolean active, long version) {
}
