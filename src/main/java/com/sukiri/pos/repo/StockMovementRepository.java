package com.sukiri.pos.repo;

import com.sukiri.pos.entity.StockMovement;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

	Optional<StockMovement> findByRequestKey(UUID requestKey);

	@EntityGraph(attributePaths = { "delivery", "createdBy" })
	Page<StockMovement> findByIngredientIdOrderByIdDesc(Long ingredientId, Pageable page);

	boolean existsByIngredientId(Long ingredientId);

}
