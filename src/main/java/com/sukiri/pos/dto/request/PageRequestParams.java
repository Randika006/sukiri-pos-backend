package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** Page numbers start at 0. */
public record PageRequestParams(@Min(0) @Max(100_000) Integer page, @Min(1) @Max(100) Integer size) {

	public PageRequestParams {
		page = page == null ? 0 : page;
		size = size == null ? 20 : size;
	}

	public Pageable toPageable() {
		return PageRequest.of(page, size);
	}

}
