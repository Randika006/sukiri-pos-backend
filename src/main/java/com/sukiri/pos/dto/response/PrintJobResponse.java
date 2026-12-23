package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.PrintJobStatus;

/**
 * @param heading such as REPRINT, or null
 * @param error why it was not confirmed, or null
 * @param content the text exactly as printed, for the preview on screen (BILL-13)
 */
public record PrintJobResponse(Long id, PrintJobStatus status, String heading, String error, String content) {
}
