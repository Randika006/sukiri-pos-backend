package com.sukiri.pos.repo;

import com.sukiri.pos.entity.DocumentType;
import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.PrintJobStatus;
import com.sukiri.pos.entity.Printer;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrintJobRepository extends JpaRepository<PrintJob, Long> {

	Optional<PrintJob> findFirstByPrinterAndStatusOrderById(Printer printer, PrintJobStatus status);

	List<PrintJob> findByPrinterAndStatus(Printer printer, PrintJobStatus status);

	boolean existsByStatusIn(List<PrintJobStatus> statuses);

	PrintJob findFirstByKotIdOrderByIdDesc(Long kotId);

	/** @return null when no such document was printed for the order */
	PrintJob findFirstByOrderIdAndDocumentTypeOrderByIdDesc(Long orderId, DocumentType type);

	/** @return null until the shift is closed */
	PrintJob findFirstByShiftIdOrderByIdDesc(Long shiftId);

}
