package com.sukiri.pos.repo;

import com.sukiri.pos.entity.CashShift;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface CashShiftRepository extends JpaRepository<CashShift, Long> {

	/** Must be the first read of the shift in the transaction. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from CashShift s where s.id = :id")
	Optional<CashShift> findByIdForUpdate(Long id);

	/** The user's shift that is not closed yet, if any */
	@Query("select s from CashShift s where s.user.id = :userId and s.closedAt is null")
	Optional<CashShift> findCurrentOf(Long userId);

	/** Locks it, so that it cannot be counted while a payment is being added. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select s from CashShift s where s.user.id = :userId and s.closedAt is null")
	Optional<CashShift> findCurrentOfForUpdate(Long userId);

	@EntityGraph(attributePaths = "user")
	List<CashShift> findByBusinessDateOrderById(LocalDate date);

	/** Shifts not closed yet come first, then the newest. */
	@EntityGraph(attributePaths = "user")
	@Query("select s from CashShift s order by case when s.closedAt is null then 0 else 1 end, s.id desc")
	Page<CashShift> findAllInOrder(Pageable page);

}
