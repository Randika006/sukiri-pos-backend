package com.sukiri.pos.service.printing;

/** The message is shown to staff, so it says what to check. */
public class PrinterException extends Exception {

	public PrinterException(String message) {
		super(message);
	}

	public PrinterException(String message, Throwable cause) {
		super(message, cause);
	}

}
