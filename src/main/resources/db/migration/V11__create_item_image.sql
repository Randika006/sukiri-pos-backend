-- Photos are kept in the database, so that a backup always holds them. A new photo gets a new id and never changes.
CREATE TABLE item_image (
    id      BINARY(16) NOT NULL PRIMARY KEY,
    content MEDIUMBLOB NOT NULL
);

ALTER TABLE item
    ADD COLUMN image_id BINARY(16),
    ADD CONSTRAINT fk_item_image FOREIGN KEY (image_id) REFERENCES item_image (id);

-- A replaced photo is deleted. Nothing else needs it.
GRANT DELETE ON item_image TO '${app_user}'@'${app_host}';
