package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.KotType;
import java.time.Instant;

/**
 * @param id also the ticket number
 * @param lastPrint the latest print, which may be a reprint
 */
public record KotResponse(Long id, KotType type, String createdBy, Instant createdAt, PrintJobResponse lastPrint) {
}
