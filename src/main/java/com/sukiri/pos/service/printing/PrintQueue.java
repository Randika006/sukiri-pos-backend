package com.sukiri.pos.service.printing;

import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.repo.PrintJobRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Saves a print job together with what it belongs to. It goes to the printer only once both are committed. */
@Component
public class PrintQueue {

	/** Heading of any repeat of a kitchen ticket or shift report */
	public static final String REPRINT = "REPRINT";

	private final PrintJobRepository jobs;

	private final ApplicationEventPublisher events;

	PrintQueue(PrintJobRepository jobs, ApplicationEventPublisher events) {
		this.jobs = jobs;
		this.events = events;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public PrintJob add(PrintJob job) {
		PrintJob saved = jobs.save(job);
		events.publishEvent(new PrintJobQueued(saved.getPrinter()));
		return saved;
	}

}
