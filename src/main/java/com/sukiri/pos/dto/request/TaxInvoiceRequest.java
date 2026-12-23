package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The buyer's details, as on their VAT registration certificate.
 * @param buyerTin may be left out only for a government body (TAX-06)
 * @param governmentBody false when left out
 */
public record TaxInvoiceRequest(
		@Pattern(regexp = RequestText.TIN, message = RequestText.TIN_MESSAGE) String buyerTin,
		@NotBlank @Size(max = 100) @Pattern(regexp = RequestText.PRINTABLE,
				message = RequestText.PRINTABLE_MESSAGE) String buyerName,
		@NotBlank @Size(max = 255) @Pattern(regexp = RequestText.PRINTABLE_LINES,
				message = RequestText.PRINTABLE_MESSAGE) String buyerAddress,
		Boolean governmentBody) {

	public TaxInvoiceRequest {
		buyerTin = RequestText.trimToNull(buyerTin);
		buyerName = RequestText.trim(buyerName);
		buyerAddress = RequestText.lines(buyerAddress);
		governmentBody = governmentBody != null && governmentBody;
	}

}
