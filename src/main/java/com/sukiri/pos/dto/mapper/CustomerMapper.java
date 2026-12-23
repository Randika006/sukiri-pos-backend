package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.CustomerResponse;
import com.sukiri.pos.entity.Customer;

public final class CustomerMapper {

	private CustomerMapper() {
	}

	public static CustomerResponse toResponse(Customer customer) {
		return new CustomerResponse(customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(),
				customer.getAddress(), customer.getTin(), customer.getNotes(), customer.isActive(),
				customer.getVersion());
	}

}
