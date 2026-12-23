package com.sukiri.pos.controller;

import com.sukiri.pos.dto.response.ItemResponse;
import com.sukiri.pos.service.ItemImageService;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
class ItemImageController {

	private final ItemImageService service;

	ItemImageController(ItemImageService service) {
		this.service = service;
	}

	/**
	 * Needs no login, because a browser cannot send one for a picture, and a menu photo is no secret. The address is random,
	 * and a new photo has a new one, so browsers can keep it.
	 */
	@GetMapping("/item-images/{imageId}")
	ResponseEntity<byte[]> image(@PathVariable UUID imageId) {
		return ResponseEntity.ok()
			.contentType(MediaType.IMAGE_JPEG)
			.cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
			.body(service.get(imageId));
	}

	@PutMapping(path = "/items/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize("hasRole('ADMIN')")
	ItemResponse replace(@PathVariable Long id, @RequestParam MultipartFile image) throws IOException {
		return service.replace(id, image.getBytes());
	}

	@DeleteMapping("/items/{id}/image")
	@PreAuthorize("hasRole('ADMIN')")
	ItemResponse remove(@PathVariable Long id) {
		return service.remove(id);
	}

}
