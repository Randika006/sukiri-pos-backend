package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.SettingsMapper;
import com.sukiri.pos.dto.request.SettingsUpdateRequest;
import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.Settings;
import com.sukiri.pos.exceptions.StaleDataException;
import com.sukiri.pos.repo.SettingsRepository;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.SettingsService;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class SettingsServiceImpl implements SettingsService {

	private static final int PERCENT_SCALE = 2;

	private final SettingsRepository repository;

	private final AuditService audit;

	SettingsServiceImpl(SettingsRepository repository, AuditService audit) {
		this.repository = repository;
		this.audit = audit;
	}

	@Override
	@Transactional(readOnly = true)
	public SettingsResponse get() {
		return SettingsMapper.toResponse(repository.findCurrent());
	}

	@Override
	public SettingsResponse update(SettingsUpdateRequest request) {
		Settings settings = repository.findCurrentForUpdate();
		StaleDataException.check(settings, request.version());
		SettingsResponse before = SettingsMapper.toResponse(settings);
		settings.setBusinessName(request.businessName());
		settings.setAddress(request.address());
		settings.setPhone(request.phone());
		settings.setReceiptFooter(request.receiptFooter());
		settings.setTin(request.tin());
		settings.setServiceChargeRate(percent(request.serviceChargeRate()));
		settings.setServiceChargeOnDineIn(request.serviceChargeOnDineIn());
		settings.setServiceChargeOnTakeaway(request.serviceChargeOnTakeaway());
		settings.setVatRegistered(request.vatRegistered());
		settings.setVatRate(percent(request.vatRate()));
		settings.setPricesIncludeServiceCharge(request.pricesIncludeServiceCharge());
		settings.setPricesIncludeVat(request.pricesIncludeVat());
		settings.setCashierDiscountLimit(percent(request.cashierDiscountLimit()));
		settings.setSsclRegistered(request.ssclRegistered());
		settings.setSsclRate(percent(request.ssclRate()));
		settings.setSsclLiableShare(percent(request.ssclLiableShare()));
		SettingsResponse after = SettingsMapper.toResponse(repository.saveAndFlush(settings));
		if (!after.equals(before)) {
			audit.record(AuditAction.SETTINGS_UPDATED, settings.getId(), before, after);
		}
		return after;
	}

	/** Validation allows at most 2 decimals, so this never rounds. */
	private static BigDecimal percent(BigDecimal value) {
		return value.setScale(PERCENT_SCALE);
	}

}
