package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.entity.Settings;

public final class SettingsMapper {

	private SettingsMapper() {
	}

	public static SettingsResponse toResponse(Settings settings) {
		return new SettingsResponse(settings.getBusinessName(), settings.getAddress(), settings.getPhone(),
				settings.getReceiptFooter(), settings.getTin(), settings.getServiceChargeRate(),
				settings.isServiceChargeOnDineIn(), settings.isServiceChargeOnTakeaway(), settings.isVatRegistered(),
				settings.getVatRate(), settings.isPricesIncludeServiceCharge(), settings.isPricesIncludeVat(),
				settings.getCashierDiscountLimit(), settings.isSsclRegistered(), settings.getSsclRate(),
				settings.getSsclLiableShare(), settings.getVersion());
	}

}
