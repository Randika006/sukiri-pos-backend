package com.sukiri.pos.service.printing;

import com.sukiri.pos.entity.Printer;

public interface PrinterClient {

	/**
	 * Returns once the printer accepted the text.
	 * @throws PrinterException when that is not certain
	 */
	void print(Printer printer, String text) throws PrinterException;

}
