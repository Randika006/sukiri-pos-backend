package com.sukiri.pos.service.printing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sukiri.pos.config.PrintingProperties;
import com.sukiri.pos.config.PrintingProperties.Mode;
import com.sukiri.pos.entity.Printer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Talks to a small stand-in for a receipt printer on this computer. */
class NetworkPrinterClientTests {

	private static final int READY = 0x12;

	private static NetworkPrinterClient client(int port) {
		return client(port, "");
	}

	private static NetworkPrinterClient client(int port, String billHost) {
		return new NetworkPrinterClient(
				new PrintingProperties(Mode.NETWORK, "127.0.0.1", billHost, port, 48, Duration.ofSeconds(2)));
	}

	/** @param answers the answer to each status question, or none for a printer that never answers */
	private static CompletableFuture<byte[]> accept(ServerSocket server, int... answers) {
		return CompletableFuture.supplyAsync(() -> {
			try (Socket socket = server.accept()) {
				ByteArrayOutputStream received = new ByteArrayOutputStream();
				for (int answer : answers) {
					received.write(socket.getInputStream().readNBytes(3));
					socket.getOutputStream().write(answer);
				}
				received.write(socket.getInputStream().readAllBytes());
				return received.toByteArray();
			}
			catch (IOException exception) {
				throw new IllegalStateException(exception);
			}
		});
	}

	private static ServerSocket printer() throws IOException {
		return new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
	}

	@Test
	void sendsTheTextAndCutsThePaper() throws Exception {
		try (ServerSocket server = printer()) {
			CompletableFuture<byte[]> received = accept(server, READY, READY);
			client(server.getLocalPort()).print(Printer.KITCHEN, "2 x Chicken Kottu\n");

			String bytes = new String(received.get(5, TimeUnit.SECONDS), StandardCharsets.ISO_8859_1);
			assertThat(bytes).contains("\u001b@", "2 x Chicken Kottu\n").endsWith("\u001dVB\0");
		}
	}

	@Test
	void printsTheTaxInvoiceTitleInBold() throws Exception {
		try (ServerSocket server = printer()) {
			CompletableFuture<byte[]> received = accept(server, READY, READY);
			client(server.getLocalPort(), "127.0.0.1").print(Printer.BILL, "  TAX INVOICE\nNot a TAX INVOICE\n");

			assertThat(new String(received.get(5, TimeUnit.SECONDS), StandardCharsets.ISO_8859_1))
				.contains("\u001bE\1  TAX INVOICE\n\u001bE\0Not a TAX INVOICE\n");
		}
	}

	@Test
	void printsOnAPrinterThatNeverAnswers() throws Exception {
		try (ServerSocket server = printer()) {
			CompletableFuture<byte[]> received = accept(server);
			client(server.getLocalPort()).print(Printer.KITCHEN, "Hello\n");

			assertThat(new String(received.get(5, TimeUnit.SECONDS), StandardCharsets.ISO_8859_1)).contains("Hello");
		}
	}

	@Test
	void sendsNothingWithoutPaperOrWithAnOpenCover() throws Exception {
		try (ServerSocket server = printer()) {
			CompletableFuture<byte[]> received = accept(server, READY, 0x72);
			assertThatThrownBy(() -> client(server.getLocalPort()).print(Printer.KITCHEN, "Hello"))
				.hasMessage("The kitchen printer is out of paper.");
			assertThat(new String(received.get(5, TimeUnit.SECONDS), StandardCharsets.ISO_8859_1))
				.doesNotContain("Hello");

			accept(server, 0x16);
			assertThatThrownBy(() -> client(server.getLocalPort()).print(Printer.KITCHEN, "Hello"))
				.hasMessage("The cover of the kitchen printer is open.");
		}
	}

	@Test
	void saysWhatToCheckWhenThePrinterIsOff() throws Exception {
		int unused;
		try (ServerSocket server = printer()) {
			unused = server.getLocalPort();
		}
		assertThatThrownBy(() -> client(unused).print(Printer.KITCHEN, "Hello"))
			.isInstanceOf(PrinterException.class)
			.hasMessage("Could not reach the kitchen printer. Check that it is on and connected.");
		assertThatThrownBy(() -> client(unused).print(Printer.BILL, "Hello"))
			.hasMessage("No address is set for the bill printer.");
	}

}
