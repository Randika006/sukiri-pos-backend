package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.CustomerCreateRequest;
import com.sukiri.pos.dto.request.CustomerUpdateRequest;
import com.sukiri.pos.dto.response.CustomerResponse;
import com.sukiri.pos.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface CustomerService {

	/** @param search part of the name or phone number, or an empty string for all */
	PageResponse<CustomerResponse> search(String search, boolean includeInactive, Pageable page);

	CustomerResponse get(Long id);

	CustomerResponse create(CustomerCreateRequest request);

	CustomerResponse update(Long id, CustomerUpdateRequest request);

}
