package com.sukiri.pos.service.printing;

/** Builds fixed-width text, line by line. Characters that printers do not have become "?". */
final class TicketText {

	private final int width;

	private final StringBuilder text = new StringBuilder();

	TicketText(int width) {
		this.width = width;
	}

	TicketText rule(char character) {
		return add(String.valueOf(character).repeat(width));
	}

	TicketText centred(String line) {
		String shown = printable(line);
		return add(" ".repeat(Math.max(0, (width - shown.length()) / 2)) + shown);
	}

	/** Breaks long text between words, with every line in the middle. */
	TicketText centredWrapped(String line) {
		String rest = printable(line).strip();
		while (rest.length() > width) {
			int space = rest.lastIndexOf(' ', width);
			int end = space > 0 ? space : width;
			centred(rest.substring(0, end));
			rest = rest.substring(end).strip();
		}
		return centred(rest);
	}

	/** One text at each edge, or on two lines when both do not fit on one. */
	TicketText sides(String left, String right) {
		String start = printable(left);
		String end = printable(right);
		int gap = width - start.length() - end.length();
		return gap > 0 ? add(start + " ".repeat(gap) + end) : wrapped("", start).wrapped("", end);
	}

	/** Breaks long text between words. Lines after the first are moved in to line up with it. */
	TicketText wrapped(String prefix, String line) {
		String indent = " ".repeat(prefix.length());
		int room = width - prefix.length();
		String start = prefix;
		String rest = printable(line);
		while (rest.length() > room) {
			int space = rest.lastIndexOf(' ', room);
			int end = space > 0 ? space : room;
			add(start + rest.substring(0, end));
			rest = rest.substring(end).strip();
			start = indent;
		}
		return add(start + rest);
	}

	private TicketText add(String line) {
		text.append(line).append('\n');
		return this;
	}

	private static String printable(String line) {
		return line.replaceAll("[^\\x20-\\x7E]", "?");
	}

	@Override
	public String toString() {
		return text.toString();
	}

}
