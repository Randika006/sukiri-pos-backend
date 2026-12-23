package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Ingredient;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface IngredientRepository extends JpaRepository<Ingredient, Long> {

	/** @param search part of the name, or an empty string for all */
	@Query("""
			select i from Ingredient i
			where locate(:search, i.name) > 0
			  and (:includeInactive = true or i.active = true)
			order by i.name, i.id""")
	Page<Ingredient> search(String search, boolean includeInactive, Pageable page);

	/** Must be the first read of the ingredient in the transaction. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Ingredient i where i.id = :id")
	Optional<Ingredient> findByIdForUpdate(Long id);

	/** Locks in ascending id order, which prevents most deadlocks. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Ingredient i where i.id in :ids order by i.id")
	List<Ingredient> findAllByIdForUpdate(Collection<Long> ids);

	/** Ingredients that have run out come first, then the largest shortfall. */
	@Query("""
			select i from Ingredient i
			where i.active = true and i.quantity <= i.lowStockLevel
			order by case when i.quantity = 0 then 0 else 1 end, i.lowStockLevel - i.quantity desc, i.name""")
	List<Ingredient> findLowStock();

	boolean existsByNameAndIdNot(String name, Long id);

}
