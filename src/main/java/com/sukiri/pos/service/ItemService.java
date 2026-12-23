package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.ItemCreateRequest;
import com.sukiri.pos.dto.request.ItemUpdateRequest;
import com.sukiri.pos.dto.response.ItemResponse;
import com.sukiri.pos.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface ItemService {

	PageResponse<ItemResponse> search(String search, Long categoryId, boolean includeInactive, Pageable page);

	ItemResponse get(Long id);

	ItemResponse create(ItemCreateRequest request);

	ItemResponse update(Long id, ItemUpdateRequest request);

	ItemResponse setAvailable(Long id, boolean available);

}
