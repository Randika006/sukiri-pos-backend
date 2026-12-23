package com.sukiri.pos.service.impl;

import com.sukiri.pos.entity.Item;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;

final class SellableItems {

	private SellableItems() {
	}

	/** Refuses an item that cannot be made now, both when it is added and when it is sent to the kitchen. */
	static void check(Item item, boolean hasRecipe) {
		String problem = null;
		if (!item.isActive()) {
			problem = " is no longer on the menu.";
		}
		else if (!item.isAvailable()) {
			problem = " is sold out.";
		}
		else if (!hasRecipe) {
			problem = " has no recipe yet, so it cannot be sold.";
		}
		if (problem != null) {
			throw new ApiException(ErrorCode.ITEM_NOT_SELLABLE, item.getName() + problem);
		}
	}

}
