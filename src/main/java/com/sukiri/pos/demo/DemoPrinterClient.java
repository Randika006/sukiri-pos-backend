package com.sukiri.pos.demo;

import com.sukiri.pos.entity.PrintJobStatus;
import com.sukiri.pos.entity.Printer;
import com.sukiri.pos.repo.PrintJobRepository;
import com.sukiri.pos.service.printing.PrinterClient;
import com.sukiri.pos.service.printing.PrinterException;
import java.time.Duration;
import java.util.List;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Keeps the tickets of the sample sales away from the printers. Everything after that prints as usual. */
@Component
@Primary
@Profile(DemoConfig.PROFILE)
class DemoPrinterClient implements PrinterClient {

	private static final List<PrintJobStatus> UNFINISHED = List.of(PrintJobStatus.PENDING, PrintJobStatus.SENDING);

	private static final Duration LONGEST_WAIT = Duration.ofMinutes(1);

	private final PrinterClient printers;

	private final PrintJobRepository jobs;

	private volatile boolean discarding;

	DemoPrinterClient(PrinterClient printers, PrintJobRepository jobs) {
		this.printers = printers;
		this.jobs = jobs;
	}

	@Override
	public void print(Printer printer, String text) throws PrinterException {
		if (!discarding) {
			printers.print(printer, text);
		}
	}

	/** Printing happens in the background, so this also waits for the last ticket before it lets others through. */
	void discardWhile(Runnable work) {
		discarding = true;
		try {
			work.run();
			waitForLastTicket();
		}
		finally {
			discarding = false;
		}
	}

	private void waitForLastTicket() {
		long end = System.nanoTime() + LONGEST_WAIT.toNanos();
		while (jobs.existsByStatusIn(UNFINISHED)) {
			if (System.nanoTime() > end) {
				throw new IllegalStateException("The tickets of the sample sales did not finish.");
			}
			try {
				Thread.sleep(50);
			}
			catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(exception);
			}
		}
	}

}
