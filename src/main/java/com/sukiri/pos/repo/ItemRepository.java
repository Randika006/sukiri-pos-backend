package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Item;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ItemRepository extends JpaRepository<Item, Long> {

	/** @param search part of the name, or an empty string for all */
	@EntityGraph(attributePaths = "category")
	@Query("""
			select i from Item i
			where locate(:search, i.name) > 0
			  and (:categoryId is null or i.category.id = :categoryId)
			  and (:includeInactive = true or i.active = true)
			order by i.name, i.id""")
	Page<Item> search(String search, Long categoryId, boolean includeInactive, Pageable page);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Item i where i.id = :id")
	Optional<Item> findByIdForUpdate(Long id);

	boolean existsByNameAndActiveTrueAndIdNot(String name, Long id);

	boolean existsByCategoryIdAndActiveTrue(Long categoryId);

}
