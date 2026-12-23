package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.BillResponse;
import com.sukiri.pos.entity.Bill;
import com.sukiri.pos.entity.OrderVoid;
import com.sukiri.pos.entity.Payment;
import com.sukiri.pos.entity.PrintJob;

public final class BillMapper {

	private BillMapper() {
	}

	/**
	 * @param payment null until the order is paid
	 * @param voided null unless the order was voided
	 */
	public static BillResponse toResponse(Bill bill, PrintJob lastPrint, Payment payment, OrderVoid voided) {
		return new BillResponse(bill.getBillNumber(), bill.isOutdated(), KotMapper.toResponse(lastPrint),
				payment == null ? null
						: new BillResponse.Payment(payment.getMethod(), payment.getAmount(), payment.getCashReceived(),
								payment.getChangeGiven(), payment.getCardReference(),
								payment.getReceivedBy().getFullName(), payment.getPaidAt()),
				voided == null ? null
						: new BillResponse.Refund(voided.getRefundMethod(), voided.getRefundAmount(), voided.getReason(),
								voided.getVoidedBy().getFullName(),
								voided.getApproval().getApprovedBy().getFullName(), voided.getVoidedAt()));
	}

}
