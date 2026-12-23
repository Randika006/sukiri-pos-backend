package com.sukiri.pos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One print of one document, with its finished text */
@Entity
public class PrintJob {

	private static final int MAX_ERROR = 255;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private Printer printer;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private DocumentType documentType;

	/** Such as REPRINT. Null when the document has none. */
	private String heading;

	@Column(columnDefinition = "text")
	private String content;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private PrintJobStatus status = PrintJobStatus.PENDING;

	private String error;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Order order;

	@ManyToOne(fetch = FetchType.LAZY)
	private Kot kot;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "created_by")
	private User createdBy;

	private Instant createdAt;

	private Instant finishedAt;

	protected PrintJob() {
	}

	public PrintJob(Kot kot, String heading, String content, User createdBy, Instant createdAt) {
		this.printer = Printer.KITCHEN;
		this.documentType = DocumentType.KOT;
		this.heading = heading;
		this.content = content;
		this.order = kot.getOrder();
		this.kot = kot;
		this.createdBy = createdBy;
		this.createdAt = createdAt;
	}

	public void startSending() {
		status = PrintJobStatus.SENDING;
	}

	public void printed(Instant at) {
		status = PrintJobStatus.PRINTED;
		finishedAt = at;
	}

	public void failed(String reason, Instant at) {
		status = PrintJobStatus.FAILED;
		error = reason.length() > MAX_ERROR ? reason.substring(0, MAX_ERROR) : reason;
		finishedAt = at;
	}

	public Long getId() {
		return id;
	}

	public Printer getPrinter() {
		return printer;
	}

	public String getHeading() {
		return heading;
	}

	public String getContent() {
		return content;
	}

	public PrintJobStatus getStatus() {
		return status;
	}

	public String getError() {
		return error;
	}

}
