package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Kot;
import com.sukiri.pos.entity.KotType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KotRepository extends JpaRepository<Kot, Long> {

	Optional<Kot> findByRequestKey(UUID requestKey);

	boolean existsByOrderIdAndType(Long orderId, KotType type);

	@EntityGraph(attributePaths = "createdBy")
	List<Kot> findByOrderIdOrderById(Long orderId);

}
