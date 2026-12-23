package com.sukiri.pos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

/** The photo of one item, always a JPEG. The random id is also its public address. */
@Entity
public class ItemImage {

	@Id
	private UUID id;

	@Column(length = 16_777_215)
	private byte[] content;

	protected ItemImage() {
	}

	public ItemImage(byte[] content) {
		this.id = UUID.randomUUID();
		this.content = content;
	}

	public UUID getId() {
		return id;
	}

	public byte[] getContent() {
		return content;
	}

}
