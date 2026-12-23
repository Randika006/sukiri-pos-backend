package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.CustomerMapper;
import com.sukiri.pos.dto.request.CustomerCreateRequest;
import com.sukiri.pos.dto.request.CustomerUpdateRequest;
import com.sukiri.pos.dto.request.PhoneNumber;
import com.sukiri.pos.dto.response.CustomerResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.entity.Customer;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.GlobalExceptionHandler.FieldError;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.exceptions.StaleDataException;
import com.sukiri.pos.repo.CustomerRepository;
import com.sukiri.pos.service.CustomerService;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class CustomerServiceImpl implements CustomerService {

	private final CustomerRepository customers;

	CustomerServiceImpl(CustomerRepository customers) {
		this.customers = customers;
	}

	@Override
	@Transactional(readOnly = true)
	public PageResponse<CustomerResponse> search(String search, boolean includeInactive, Pageable page) {
		return PageResponse.of(customers.search(search.strip(), PhoneNumber.startOf(search),
				PhoneNumber.partOf(search), includeInactive, page), CustomerMapper::toResponse);
	}

	@Override
	@Transactional(readOnly = true)
	public CustomerResponse get(Long id) {
		return CustomerMapper.toResponse(find(id));
	}

	@Override
	public CustomerResponse create(CustomerCreateRequest request) {
		checkPhone(request.phone(), null);
		Customer customer = new Customer();
		customer.setName(request.name());
		customer.setPhone(request.phone());
		customer.setEmail(request.email());
		customer.setAddress(request.address());
		customer.setTin(request.tin());
		customer.setNotes(request.notes());
		return CustomerMapper.toResponse(customers.saveAndFlush(customer));
	}

	@Override
	public CustomerResponse update(Long id, CustomerUpdateRequest request) {
		Customer customer = find(id);
		StaleDataException.check(customer, request.version());
		checkPhone(request.phone(), id);
		customer.setName(request.name());
		customer.setPhone(request.phone());
		customer.setEmail(request.email());
		customer.setAddress(request.address());
		customer.setTin(request.tin());
		customer.setNotes(request.notes());
		customer.setActive(request.active());
		return CustomerMapper.toResponse(customers.saveAndFlush(customer));
	}

	private Customer find(Long id) {
		return customers.findById(id).orElseThrow(() -> new NotFoundException("Customer"));
	}

	/** Names the other customer, so that staff can use that record instead of adding a second one. */
	private void checkPhone(String phone, Long ownId) {
		customers.findByPhone(phone).filter(other -> !other.getId().equals(ownId)).ifPresent(other -> {
			String message = other.isActive() ? "This number already belongs to " + other.getName() + "."
					: "This number belongs to " + other.getName() + ", who was removed. Restore them instead.";
			throw new ApiException(ErrorCode.DUPLICATE_PHONE, message,
					Map.of("errors", List.of(new FieldError("phone", message))));
		});
	}

}
