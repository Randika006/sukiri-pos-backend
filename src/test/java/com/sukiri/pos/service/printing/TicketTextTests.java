package com.sukiri.pos.service.printing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TicketTextTests {

	@Test
	void keepsEveryLineWithinTheWidth() {
		String text = new TicketText(20).centred("KOT")
			.sides("Order: 1", "Table: 5")
			.sides("23/12/2026 19:42", "By: Nimal")
			.wrapped("10 x ", "Special Mixed Seafood Fried Rice")
			.wrapped("", "Supercalifragilisticexpialidocious")
			.toString();

		assertThat(text).isEqualTo("""
				        KOT
				Order: 1    Table: 5
				23/12/2026 19:42
				By: Nimal
				10 x Special Mixed
				     Seafood Fried
				     Rice
				Supercalifragilistic
				expialidocious
				""");
	}

	@Test
	void replacesWhatPrintersDoNotHave() {
		assertThat(new TicketText(20).wrapped("", "නිමල් é").toString()).matches("[?]+ [?]\n");
	}

}
