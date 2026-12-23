package com.sukiri.pos.repo;

import com.sukiri.pos.entity.TaxInvoice;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaxInvoiceRepository extends JpaRepository<TaxInvoice, Long> {

	Optional<TaxInvoice> findByOrderId(Long orderId);

}
