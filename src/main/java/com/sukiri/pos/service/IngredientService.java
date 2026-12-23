package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.IngredientCreateRequest;
import com.sukiri.pos.dto.request.IngredientUpdateRequest;
import com.sukiri.pos.dto.response.IngredientResponse;
import com.sukiri.pos.dto.response.LowStockResponse;
import com.sukiri.pos.dto.response.PageResponse;
import java.util.List;
import org.springframework.data.domain.Pageable;

public interface IngredientService {

	PageResponse<IngredientResponse> search(String search, boolean includeInactive, Pageable page);

	IngredientResponse get(Long id);

	IngredientResponse create(IngredientCreateRequest request);

	IngredientResponse update(Long id, IngredientUpdateRequest request);

	List<LowStockResponse> lowStock();

}
