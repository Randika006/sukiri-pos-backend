package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Bill;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillRepository extends JpaRepository<Bill, Long> {

	Optional<Bill> findByOrderId(Long orderId);

}
