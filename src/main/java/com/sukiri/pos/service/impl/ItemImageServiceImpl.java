package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.response.ItemResponse;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.entity.ItemImage;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.ItemImageRepository;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.ItemImageService;
import com.sukiri.pos.service.ItemService;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class ItemImageServiceImpl implements ItemImageService {

	private final ItemRepository items;

	private final ItemImageRepository images;

	private final ItemService itemService;

	private final AuditService audit;

	private final TransactionTemplate transaction;

	ItemImageServiceImpl(ItemRepository items, ItemImageRepository images, ItemService itemService, AuditService audit,
			TransactionTemplate transaction) {
		this.items = items;
		this.images = images;
		this.itemService = itemService;
		this.audit = audit;
		this.transaction = transaction;
	}

	@Override
	@Transactional(readOnly = true)
	public byte[] get(UUID imageId) {
		return images.findById(imageId).orElseThrow(() -> new NotFoundException("Photo")).getContent();
	}

	/** Converting takes a moment, so it is done before the item is locked. */
	@Override
	public ItemResponse replace(Long itemId, byte[] upload) {
		byte[] jpeg = PhotoConverter.toSmallJpeg(upload);
		return transaction.execute(status -> change(itemId, new ItemImage(jpeg)));
	}

	@Override
	public ItemResponse remove(Long itemId) {
		return transaction.execute(status -> change(itemId, null));
	}

	/** @param image null for none */
	private ItemResponse change(Long itemId, ItemImage image) {
		Item item = items.findByIdForUpdate(itemId).orElseThrow(() -> new NotFoundException("Item"));
		UUID old = item.getImageId();
		if (image == null && old == null) {
			return itemService.get(itemId);
		}
		ItemResponse before = itemService.get(itemId);
		item.setImageId(image == null ? null : images.saveAndFlush(image).getId());
		items.saveAndFlush(item);
		if (old != null) {
			images.deleteById(old);
			images.flush();
		}
		ItemResponse after = itemService.get(itemId);
		audit.record(AuditAction.ITEM_UPDATED, itemId, before, after);
		return after;
	}

}
