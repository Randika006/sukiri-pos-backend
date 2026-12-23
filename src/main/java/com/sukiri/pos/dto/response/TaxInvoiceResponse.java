package com.sukiri.pos.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * @param buyerTin null only for a government body that is not VAT-registered
 * @param cancelledAt null unless the order was voided
 */
public record TaxInvoiceResponse(String number, LocalDate invoiceDate, LocalDate supplyDate, String buyerTin,
		String buyerName, String buyerAddress, BigDecimal valueOfSupply, BigDecimal vat, BigDecimal total,
		String issuedBy, Instant cancelledAt, PrintJobResponse lastPrint) {
}
