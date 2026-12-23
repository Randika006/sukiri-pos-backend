package com.sukiri.pos.service.printing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.PrintJobStatus;
import com.sukiri.pos.entity.Printer;
import com.sukiri.pos.repo.PrintJobRepository;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;

class PrintWorkerTests {

	private final PrintJob first = job(1);

	private final PrintJob second = job(2);

	private final List<PrintJob> saved = List.of(first, second);

	private final List<String> printed = new CopyOnWriteArrayList<>();

	private final CountDownLatch printerIsSlow = new CountDownLatch(1);

	private final PrintJobRepository jobs = mock();

	private final PlatformTransactionManager database = mock();

	private volatile boolean databaseIsDown;

	private final AtomicInteger refused = new AtomicInteger();

	private volatile Runnable whilePrinting = () -> {
	};

	private PrintWorker worker;

	private static PrintJob job(long id) {
		PrintJob job = PrintJob.ofDayEnd("Ticket " + id, null, null);
		ReflectionTestUtils.setField(job, "id", id);
		return job;
	}

	private List<PrintJob> with(PrintJobStatus status) {
		return saved.stream().filter(job -> job.getStatus() == status).toList();
	}

	@BeforeEach
	void start() {
		when(database.getTransaction(any())).thenAnswer(call -> {
			if (databaseIsDown) {
				if (Thread.currentThread().getName().equals("print-bill")) {
					refused.incrementAndGet();
				}
				throw new CannotCreateTransactionException("no connection");
			}
			return null;
		});
		when(jobs.findFirstByPrinterAndStatusOrderById(Printer.BILL, PrintJobStatus.PENDING))
			.thenAnswer(call -> with(PrintJobStatus.PENDING).stream().findFirst());
		when(jobs.findFirstByPrinterAndStatusOrderById(Printer.KITCHEN, PrintJobStatus.PENDING))
			.thenReturn(Optional.empty());
		when(jobs.findByPrinterAndStatus(Printer.BILL, PrintJobStatus.SENDING))
			.thenAnswer(call -> with(PrintJobStatus.SENDING));
		when(jobs.findById(any()))
			.thenAnswer(call -> saved.stream().filter(job -> job.getId().equals(call.getArgument(0))).findFirst());
		worker = new PrintWorker(jobs, (printer, content) -> {
			printed.add(content);
			whilePrinting.run();
		}, database, Clock.systemUTC());
	}

	@AfterEach
	void stop() {
		printerIsSlow.countDown();
		worker.stop();
	}

	@Test
	void aTicketIsNotLeftPrintingWhenTheDatabaseFails() {
		whilePrinting = () -> databaseIsDown = true;
		worker.wakeAll();
		// The result could not be saved, and a second look finds the database still down.
		await().until(() -> refused.get() == 1);
		worker.wakeAll();
		await().until(() -> refused.get() == 2);
		assertThat(first.getStatus()).isEqualTo(PrintJobStatus.SENDING);

		whilePrinting = () -> {
		};
		databaseIsDown = false;
		worker.wakeAll();

		await().untilAsserted(() -> assertThat(second.getStatus()).isEqualTo(PrintJobStatus.PRINTED));
		assertThat(first.getStatus()).isEqualTo(PrintJobStatus.FAILED);
		assertThat(first.getError()).contains("not known");
		// It may have printed, so it is not sent again.
		assertThat(printed).containsExactly("Ticket 1", "Ticket 2");
	}

	@Test
	void aSlowPrinterIsNotInterrupted() {
		whilePrinting = () -> {
			try {
				printerIsSlow.await();
			}
			catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
			}
		};
		worker.wakeAll();
		await().until(() -> !printed.isEmpty());
		worker.wakeAll();
		worker.wakeAll();
		assertThat(first.getStatus()).isEqualTo(PrintJobStatus.SENDING);

		printerIsSlow.countDown();
		await().untilAsserted(
				() -> assertThat(saved).extracting(PrintJob::getStatus).containsOnly(PrintJobStatus.PRINTED));
	}

}
