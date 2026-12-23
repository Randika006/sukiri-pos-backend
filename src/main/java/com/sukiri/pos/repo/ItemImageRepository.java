package com.sukiri.pos.repo;

import com.sukiri.pos.entity.ItemImage;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemImageRepository extends JpaRepository<ItemImage, UUID> {

}
