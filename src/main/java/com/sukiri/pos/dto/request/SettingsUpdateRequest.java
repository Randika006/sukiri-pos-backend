package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Rates are percentages from 0 to 100, with up to 2 decimals. */
public record SettingsUpdateRequest(
		@NotBlank @Size(max = 100) @Pattern(regexp = LINE, message = PRINTABLE) String businessName,
		@Size(max = 255) @Pattern(regexp = LINES, message = PRINTABLE) String address,
		@Pattern(regexp = PHONE, message = "Enter a Sri Lankan number, such as 011 234 5678 or +94 77 123 4567.") String phone,
		@Size(max = 255) @Pattern(regexp = LINES, message = PRINTABLE) String receiptFooter,
		@Pattern(regexp = "\\d{9}", message = "A TIN has exactly 9 digits.") String tin,
		@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal serviceChargeRate,
		@NotNull Boolean serviceChargeOnDineIn,
		@NotNull Boolean serviceChargeOnTakeaway,
		@NotNull Boolean vatRegistered,
		@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal vatRate,
		@NotNull Boolean pricesIncludeServiceCharge,
		@NotNull Boolean pricesIncludeVat,
		@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal cashierDiscountLimit,
		@NotNull Boolean ssclRegistered,
		@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal ssclRate,
		@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal ssclLiableShare,
		@NotNull Long version) {

	/** Bills are printed in English, so only characters every receipt printer has are allowed (BILL-10). */
	private static final String LINE = "[\\x20-\\x7E]*";

	private static final String LINES = "[\\x20-\\x7E\\n]*";

	private static final String PRINTABLE = "Use English letters, numbers and common symbols only.";

	private static final String PHONE = "(\\+94|0)([ -]?\\d){9}";

	public SettingsUpdateRequest {
		businessName = RequestText.trim(businessName);
		address = lines(address);
		phone = RequestText.trimToNull(phone);
		receiptFooter = lines(receiptFooter);
		tin = RequestText.trimToNull(tin);
	}

	private static String lines(String text) {
		return RequestText.trimToNull(text == null ? null : text.replace("\r\n", "\n"));
	}

}
