package com.sukiri.pos.service.printing;

import com.sukiri.pos.entity.Printer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Stands in for the printers during development. */
@Component
@ConditionalOnProperty(name = "app.printing.mode", havingValue = "LOG")
class LogPrinterClient implements PrinterClient {

	private static final Logger log = LoggerFactory.getLogger(LogPrinterClient.class);

	@Override
	public void print(Printer printer, String text) {
		log.info("{} printer:\n{}", printer, text);
	}

}
