package com.sukiri.pos.service.printing;

import com.sukiri.pos.config.PrintingProperties;
import com.sukiri.pos.entity.Printer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Sends text to an ESC/POS receipt printer over the network. */
@Component
@ConditionalOnProperty(name = "app.printing.mode", havingValue = "NETWORK")
class NetworkPrinterClient implements PrinterClient {

	private static final byte[] RESET = { 0x1B, '@' };

	private static final byte[] TALL_TEXT = { 0x1B, '!', 0x10 };

	private static final byte[] BOLD_ON = { 0x1B, 'E', 1 };

	private static final byte[] BOLD_OFF = { 0x1B, 'E', 0 };

	private static final byte[] FEED = { '\n', '\n', '\n', '\n' };

	private static final byte[] CUT = { 0x1D, 'V', 'B', 0 };

	/** Asks for a status at once, even when the printer is offline. */
	private static final byte[] STATUS = { 0x10, 0x04 };

	private static final int WHY_OFFLINE = 2;

	private static final int PAPER = 4;

	private static final int COVER_OPEN = 0x04;

	private static final int PAPER_OUT = 0x60;

	/** Many printers never answer, which is fine. */
	private static final int STATUS_WAIT_MILLIS = 500;

	private final PrintingProperties properties;

	NetworkPrinterClient(PrintingProperties properties) {
		this.properties = properties;
	}

	@Override
	public void print(Printer printer, String text) throws PrinterException {
		String host = printer == Printer.KITCHEN ? properties.kitchenHost() : properties.billHost();
		String name = printer.name().toLowerCase() + " printer";
		if (host == null || host.isBlank()) {
			throw new PrinterException("No address is set for the " + name + ".");
		}
		int timeout = Math.toIntExact(properties.timeout().toMillis());
		try (Socket socket = new Socket()) {
			socket.connect(new InetSocketAddress(host, properties.port()), timeout);
			socket.setSoTimeout(STATUS_WAIT_MILLIS);
			OutputStream out = socket.getOutputStream();
			checkReady(socket.getInputStream(), out, name);
			out.write(document(printer, text));
			out.flush();
			socket.shutdownOutput();
		}
		catch (IOException exception) {
			throw new PrinterException("Could not reach the " + name + ". Check that it is on and connected.", exception);
		}
	}

	private static void checkReady(InputStream in, OutputStream out, String name) throws IOException, PrinterException {
		int offline = status(in, out, WHY_OFFLINE);
		if (offline < 0) {
			return;
		}
		if ((offline & COVER_OPEN) != 0) {
			throw new PrinterException("The cover of the " + name + " is open.");
		}
		int paper = status(in, out, PAPER);
		if (paper >= 0 && (paper & PAPER_OUT) == PAPER_OUT) {
			throw new PrinterException("The " + name + " is out of paper.");
		}
	}

	/** @return the status byte, or -1 when the printer does not answer */
	private static int status(InputStream in, OutputStream out, int kind) throws IOException {
		out.write(STATUS);
		out.write(kind);
		out.flush();
		try {
			return in.read();
		}
		catch (SocketTimeoutException noAnswer) {
			return -1;
		}
	}

	private static byte[] document(Printer printer, String text) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		bytes.writeBytes(RESET);
		if (printer == Printer.KITCHEN) {
			// Easier to read from a distance, and just as many characters on a line
			bytes.writeBytes(TALL_TEXT);
		}
		text.lines().forEach(line -> {
			// The law wants this title to stand out (TAX-04).
			boolean bold = line.strip().equals(TaxInvoiceLayout.TITLE);
			bytes.writeBytes(bold ? BOLD_ON : new byte[0]);
			bytes.writeBytes((line + "\n").getBytes(StandardCharsets.US_ASCII));
			bytes.writeBytes(bold ? BOLD_OFF : new byte[0]);
		});
		bytes.writeBytes(FEED);
		bytes.writeBytes(CUT);
		return bytes.toByteArray();
	}

}
