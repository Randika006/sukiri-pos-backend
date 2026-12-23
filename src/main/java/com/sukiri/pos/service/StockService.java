package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.AdjustmentRequest;
import com.sukiri.pos.dto.request.DeliveryRequest;
import com.sukiri.pos.dto.request.WastageRequest;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.dto.response.StockMovementResponse;
import org.springframework.data.domain.Pageable;

/** Changes stock. Repeating a request with the same key returns the first result and changes nothing. */
public interface StockService {

	StockMovementResponse receive(Long ingredientId, DeliveryRequest request);

	StockMovementResponse recordWastage(Long ingredientId, WastageRequest request);

	StockMovementResponse adjust(Long ingredientId, AdjustmentRequest request);

	PageResponse<StockMovementResponse> movements(Long ingredientId, Pageable page);

}
