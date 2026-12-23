package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Payment;
import com.sukiri.pos.entity.PaymentMethod;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

	Optional<Payment> findByOrderId(Long orderId);

	@Query("select coalesce(sum(p.amount), 0) from Payment p where p.shift.id = :shiftId and p.method = :method")
	BigDecimal total(Long shiftId, PaymentMethod method);

}
