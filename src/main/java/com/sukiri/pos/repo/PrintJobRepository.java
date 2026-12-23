package com.sukiri.pos.repo;

import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.PrintJobStatus;
import com.sukiri.pos.entity.Printer;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrintJobRepository extends JpaRepository<PrintJob, Long> {

	Optional<PrintJob> findFirstByPrinterAndStatusOrderById(Printer printer, PrintJobStatus status);

	List<PrintJob> findByStatus(PrintJobStatus status);

	PrintJob findFirstByKotIdOrderByIdDesc(Long kotId);

	/** @return null until the shift is closed */
	PrintJob findFirstByShiftIdOrderByIdDesc(Long shiftId);

}
