package com.sukiri.pos.repo;

import com.sukiri.pos.entity.OrderVoid;
import com.sukiri.pos.entity.PaymentMethod;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderVoidRepository extends JpaRepository<OrderVoid, Long> {

	Optional<OrderVoid> findByOrderId(Long orderId);

	@Query("""
			select coalesce(sum(v.refundAmount), 0) from OrderVoid v
			where v.shift.id = :shiftId and v.refundMethod = :method""")
	BigDecimal totalRefunds(Long shiftId, PaymentMethod method);

}
