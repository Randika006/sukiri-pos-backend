package com.sukiri.pos.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sukiri.pos.entity.Printer;
import com.sukiri.pos.repo.PrintJobRepository;
import com.sukiri.pos.service.printing.PrinterException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DemoPrinterClientTests {

	private final List<String> printed = new ArrayList<>();

	private final PrintJobRepository jobs = mock();

	private final DemoPrinterClient client = new DemoPrinterClient((printer, text) -> printed.add(text), jobs);

	@Test
	void discardsUntilTheLastSampleTicketIsDone() {
		// The first look finds a ticket that a printer thread has yet to send.
		when(jobs.existsByStatusIn(anyList())).thenAnswer(call -> {
			print("sample, late");
			return true;
		}).thenReturn(false);

		client.discardWhile(() -> print("sample"));
		print("real");

		assertThat(printed).containsExactly("real");
	}

	@Test
	void printsAgainAfterAFailure() {
		assertThatThrownBy(() -> client.discardWhile(() -> {
			throw new IllegalStateException("No sales");
		})).hasMessage("No sales");
		print("real");

		assertThat(printed).containsExactly("real");
	}

	private void print(String text) {
		try {
			client.print(Printer.KITCHEN, text);
		}
		catch (PrinterException exception) {
			throw new AssertionError(exception);
		}
	}

}
