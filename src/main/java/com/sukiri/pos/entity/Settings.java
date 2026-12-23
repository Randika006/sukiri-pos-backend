package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import java.math.BigDecimal;

/** The one row of settings, added by the migration. Rates are percentages, so 18.00 means 18%. */
@Entity
public class Settings extends EditableEntity {

	private String businessName;

	private String address;

	private String phone;

	private String receiptFooter;

	private String tin;

	private BigDecimal serviceChargeRate;

	private boolean serviceChargeOnDineIn;

	private boolean serviceChargeOnTakeaway;

	private boolean vatRegistered;

	private BigDecimal vatRate;

	private boolean pricesIncludeServiceCharge;

	private boolean pricesIncludeVat;

	private BigDecimal cashierDiscountLimit;

	private boolean ssclRegistered;

	private BigDecimal ssclRate;

	private BigDecimal ssclLiableShare;

	protected Settings() {
	}

	public String getBusinessName() {
		return businessName;
	}

	public void setBusinessName(String businessName) {
		this.businessName = businessName;
	}

	public String getAddress() {
		return address;
	}

	public void setAddress(String address) {
		this.address = address;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public String getReceiptFooter() {
		return receiptFooter;
	}

	public void setReceiptFooter(String receiptFooter) {
		this.receiptFooter = receiptFooter;
	}

	public String getTin() {
		return tin;
	}

	public void setTin(String tin) {
		this.tin = tin;
	}

	public BigDecimal getServiceChargeRate() {
		return serviceChargeRate;
	}

	public void setServiceChargeRate(BigDecimal serviceChargeRate) {
		this.serviceChargeRate = serviceChargeRate;
	}

	public boolean isServiceChargeOnDineIn() {
		return serviceChargeOnDineIn;
	}

	public void setServiceChargeOnDineIn(boolean serviceChargeOnDineIn) {
		this.serviceChargeOnDineIn = serviceChargeOnDineIn;
	}

	public boolean isServiceChargeOnTakeaway() {
		return serviceChargeOnTakeaway;
	}

	public void setServiceChargeOnTakeaway(boolean serviceChargeOnTakeaway) {
		this.serviceChargeOnTakeaway = serviceChargeOnTakeaway;
	}

	public boolean isVatRegistered() {
		return vatRegistered;
	}

	public void setVatRegistered(boolean vatRegistered) {
		this.vatRegistered = vatRegistered;
	}

	public BigDecimal getVatRate() {
		return vatRate;
	}

	public void setVatRate(BigDecimal vatRate) {
		this.vatRate = vatRate;
	}

	public boolean isPricesIncludeServiceCharge() {
		return pricesIncludeServiceCharge;
	}

	public void setPricesIncludeServiceCharge(boolean pricesIncludeServiceCharge) {
		this.pricesIncludeServiceCharge = pricesIncludeServiceCharge;
	}

	public boolean isPricesIncludeVat() {
		return pricesIncludeVat;
	}

	public void setPricesIncludeVat(boolean pricesIncludeVat) {
		this.pricesIncludeVat = pricesIncludeVat;
	}

	public BigDecimal getCashierDiscountLimit() {
		return cashierDiscountLimit;
	}

	public void setCashierDiscountLimit(BigDecimal cashierDiscountLimit) {
		this.cashierDiscountLimit = cashierDiscountLimit;
	}

	public boolean isSsclRegistered() {
		return ssclRegistered;
	}

	public void setSsclRegistered(boolean ssclRegistered) {
		this.ssclRegistered = ssclRegistered;
	}

	public BigDecimal getSsclRate() {
		return ssclRate;
	}

	public void setSsclRate(BigDecimal ssclRate) {
		this.ssclRate = ssclRate;
	}

	public BigDecimal getSsclLiableShare() {
		return ssclLiableShare;
	}

	public void setSsclLiableShare(BigDecimal ssclLiableShare) {
		this.ssclLiableShare = ssclLiableShare;
	}

}
