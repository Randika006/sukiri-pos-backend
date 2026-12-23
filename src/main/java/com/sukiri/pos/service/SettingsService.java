package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.SettingsUpdateRequest;
import com.sukiri.pos.dto.response.SettingsResponse;

public interface SettingsService {

	SettingsResponse get();

	/** Affects new orders only, because an order keeps the rates it was created with (CALC-07). */
	SettingsResponse update(SettingsUpdateRequest request);

}
