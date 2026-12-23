package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.MovementType;
import java.math.BigDecimal;
import java.time.Instant;

/** @param delivery null unless the movement is a delivery */
public record StockMovementResponse(Long id, Long ingredientId, MovementType type, BigDecimal quantityChange,
		BigDecimal quantityAfter, BigDecimal unitCost, String reason, Instant createdAt, DeliveryDetails delivery) {

	public record DeliveryDetails(BigDecimal costBeforeVat, BigDecimal vatPaid, boolean vatReclaimable) {
	}

}
