package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A copy of every detail at the moment it was issued (TAX-11). The database allows only the cancellation to be changed, so
 * updates must name just that column.
 */
@Entity
@DynamicUpdate
public class TaxInvoice {

	/** Name, address and TIN, as on the VAT registration certificate */
	public record Party(String tin, String name, String address) {
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private Order order;

	private String invoiceNumber;

	private LocalDate invoiceDate;

	private LocalDate supplyDate;

	private String sellerTin;

	private String sellerName;

	private String sellerAddress;

	private String sellerPhone;

	/** Null only for a government body that is not VAT-registered (TAX-06) */
	private String buyerTin;

	private String buyerName;

	private String buyerAddress;

	private boolean governmentBody;

	/** The net subtotal and the service charge, because VAT is charged on both */
	private BigDecimal valueOfSupply;

	private BigDecimal vatRate;

	private BigDecimal vat;

	private BigDecimal total;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private PaymentMethod paymentMethod;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "issued_by")
	private User issuedBy;

	private Instant issuedAt;

	private Instant cancelledAt;

	protected TaxInvoice() {
	}

	public TaxInvoice(Payment payment, String invoiceNumber, LocalDate invoiceDate, Party seller, String sellerPhone,
			Party buyer, boolean governmentBody, User issuedBy, Instant issuedAt) {
		this.order = payment.getOrder();
		this.invoiceNumber = invoiceNumber;
		this.invoiceDate = invoiceDate;
		this.supplyDate = order.getBusinessDate();
		this.sellerTin = seller.tin();
		this.sellerName = seller.name();
		this.sellerAddress = seller.address();
		this.sellerPhone = sellerPhone;
		this.buyerTin = buyer.tin();
		this.buyerName = buyer.name();
		this.buyerAddress = buyer.address();
		this.governmentBody = governmentBody;
		this.valueOfSupply = order.getNetSubtotal().add(order.getServiceCharge());
		this.vatRate = order.getVatRate();
		this.vat = order.getVat();
		this.total = order.getTotal();
		this.paymentMethod = payment.getMethod();
		this.issuedBy = issuedBy;
		this.issuedAt = issuedAt;
	}

	/** The number is kept and never used again (TAX-10). */
	public void cancel(Instant at) {
		cancelledAt = at;
	}

	public Order getOrder() {
		return order;
	}

	public String getInvoiceNumber() {
		return invoiceNumber;
	}

	public LocalDate getInvoiceDate() {
		return invoiceDate;
	}

	public LocalDate getSupplyDate() {
		return supplyDate;
	}

	public String getSellerTin() {
		return sellerTin;
	}

	public String getSellerName() {
		return sellerName;
	}

	public String getSellerAddress() {
		return sellerAddress;
	}

	public String getSellerPhone() {
		return sellerPhone;
	}

	public String getBuyerTin() {
		return buyerTin;
	}

	public String getBuyerName() {
		return buyerName;
	}

	public String getBuyerAddress() {
		return buyerAddress;
	}

	public BigDecimal getValueOfSupply() {
		return valueOfSupply;
	}

	public BigDecimal getVatRate() {
		return vatRate;
	}

	public BigDecimal getVat() {
		return vat;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public PaymentMethod getPaymentMethod() {
		return paymentMethod;
	}

	public User getIssuedBy() {
		return issuedBy;
	}

	public Instant getCancelledAt() {
		return cancelledAt;
	}

}
