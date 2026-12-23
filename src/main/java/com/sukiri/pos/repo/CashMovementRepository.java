package com.sukiri.pos.repo;

import com.sukiri.pos.entity.CashMovement;
import com.sukiri.pos.entity.CashMovementType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CashMovementRepository extends JpaRepository<CashMovement, Long> {

	Optional<CashMovement> findByRequestKey(UUID requestKey);

	@EntityGraph(attributePaths = "createdBy")
	List<CashMovement> findByShiftIdOrderById(Long shiftId);

	@Query("select coalesce(sum(m.amount), 0) from CashMovement m where m.shift.id = :shiftId and m.type = :type")
	BigDecimal total(Long shiftId, CashMovementType type);

}
