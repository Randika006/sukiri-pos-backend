package com.sukiri.pos.service;

import com.sukiri.pos.dto.response.ItemResponse;
import java.util.UUID;

public interface ItemImageService {

	/** @return the photo as a JPEG */
	byte[] get(UUID imageId);

	/** @param upload a JPEG or PNG. It replaces any earlier photo. */
	ItemResponse replace(Long itemId, byte[] upload);

	ItemResponse remove(Long itemId);

}
