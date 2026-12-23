package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<Order, Long> {

	/** Must be the first read of the order in the transaction. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from Order o where o.id = :id")
	Optional<Order> findByIdForUpdate(Long id);

	Optional<Order> findByRequestKey(UUID requestKey);

	/** Newest first. A filter that is null, or false for {@code open}, is not applied. */
	@EntityGraph(attributePaths = { "customer", "createdBy" })
	@Query("""
			select o from Order o
			where (:number is null or o.id = :number)
			  and (:status is null or o.status = :status)
			  and (:open = false or o.status in (com.sukiri.pos.entity.OrderStatus.DRAFT,
			      com.sukiri.pos.entity.OrderStatus.SENT))
			  and (:from is null or o.createdAt >= :from)
			  and (:before is null or o.createdAt < :before)
			  and (:customerId is null or o.customer.id = :customerId)
			order by o.id desc""")
	Page<Order> search(Long number, OrderStatus status, boolean open, Instant from, Instant before, Long customerId,
			Pageable page);

	@Query("""
			select coalesce(sum(o.total), 0) from Order o
			where o.customer.id = :customerId and o.status = com.sukiri.pos.entity.OrderStatus.PAID""")
	BigDecimal totalSpentBy(Long customerId);

}
