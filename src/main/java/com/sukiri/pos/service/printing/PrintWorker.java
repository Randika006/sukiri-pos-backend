package com.sukiri.pos.service.printing;

import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.PrintJobStatus;
import com.sukiri.pos.entity.Printer;
import com.sukiri.pos.repo.PrintJobRepository;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends saved print jobs to the printers. Each printer has one thread, so its tickets stay in order and a printer that is
 * off does not delay the other. A failed job is never sent again by itself, because it may have printed after all.
 */
@Component
class PrintWorker {

	private static final Logger log = LoggerFactory.getLogger(PrintWorker.class);

	private final PrintJobRepository jobs;

	private final PrinterClient client;

	private final TransactionTemplate transaction;

	private final Clock clock;

	private final Map<Printer, ExecutorService> threads = new EnumMap<>(Printer.class);

	PrintWorker(PrintJobRepository jobs, PrinterClient client, PlatformTransactionManager transactions, Clock clock) {
		this.jobs = jobs;
		this.client = client;
		this.transaction = new TransactionTemplate(transactions);
		this.clock = clock;
		for (Printer printer : Printer.values()) {
			threads.put(printer, Executors.newSingleThreadExecutor(
					Thread.ofPlatform().daemon().name("print-" + printer.name().toLowerCase()).factory()));
		}
	}

	@TransactionalEventListener
	void onQueued(PrintJobQueued event) {
		wake(event.printer());
	}

	/** Also picks up jobs left behind, for example because the database could not be reached for a moment. */
	@EventListener(ApplicationReadyEvent.class)
	@Scheduled(initialDelay = 15_000, fixedDelay = 15_000)
	void wakeAll() {
		threads.keySet().forEach(this::wake);
	}

	private void wake(Printer printer) {
		threads.get(printer).execute(() -> {
			try {
				giveUpUnfinished(printer);
				while (printNext(printer)) {
					// Until nothing is waiting
				}
			}
			catch (RuntimeException exception) {
				log.error("Printing on the {} printer stopped. It is tried again shortly.", printer, exception);
			}
		});
	}

	/**
	 * Only this printer's own thread sends its jobs, one after the other. So a job that is still being sent when the thread
	 * begins again was cut off, by a stop of the server or a failure of the database.
	 */
	private void giveUpUnfinished(Printer printer) {
		transaction.executeWithoutResult(status -> jobs.findByPrinterAndStatus(printer, PrintJobStatus.SENDING)
			.forEach(job -> job.failed("The server was interrupted. It is not known whether this was printed.",
					clock.instant())));
	}

	/** @return false when nothing was waiting */
	private boolean printNext(Printer printer) {
		PrintJob job = transaction.execute(status -> {
			PrintJob next = jobs.findFirstByPrinterAndStatusOrderById(printer, PrintJobStatus.PENDING).orElse(null);
			if (next != null) {
				next.startSending();
			}
			return next;
		});
		if (job == null) {
			return false;
		}
		String failure = null;
		try {
			client.print(printer, job.getContent());
		}
		catch (PrinterException exception) {
			log.warn("Print job {} failed: {}", job.getId(), exception.getMessage(), exception.getCause());
			failure = exception.getMessage();
		}
		catch (RuntimeException exception) {
			log.error("Print job {} failed.", job.getId(), exception);
			failure = "The printer could not be used.";
		}
		finish(job.getId(), failure);
		return true;
	}

	private void finish(Long id, String failure) {
		transaction.executeWithoutResult(status -> {
			PrintJob job = jobs.findById(id).orElseThrow();
			if (failure == null) {
				job.printed(clock.instant());
			}
			else {
				job.failed(failure, clock.instant());
			}
		});
	}

	@PreDestroy
	void stop() {
		threads.values().forEach(ExecutorService::shutdown);
	}

}
