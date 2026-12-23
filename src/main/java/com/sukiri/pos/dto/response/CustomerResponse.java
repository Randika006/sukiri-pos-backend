package com.sukiri.pos.dto.response;

/**
 * @param phone in one form, such as +94771234567
 * @param tin the Taxpayer Identification Number, used on tax invoices
 */
public record CustomerResponse(Long id, String name, String phone, String email, String address, String tin,
		String notes, boolean active, long version) {
}
