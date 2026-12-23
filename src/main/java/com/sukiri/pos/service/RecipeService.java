package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.RecipeRequest;
import com.sukiri.pos.dto.response.RecipeResponse;

public interface RecipeService {

	RecipeResponse get(Long itemId);

	RecipeResponse replace(Long itemId, RecipeRequest request);

}
