package com.miapay.miapaylite.operator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Read-only view of the idempotence register. Rows are written by OperatorDebitRepository's queries
// (the INSERT ... ON CONFLICT cannot be expressed with save()), never by persisting this entity.
@Entity
@Table(name = "operator_debits")
public class OperatorDebit {

	public enum Status {
		/** Claimed by a transaction still running. Never visible once committed. */
		PENDING,
		DEBITED,
		INSUFFICIENT_FUNDS
	}

	@Id
	@Column(name = "transaction_id", length = 64)
	private String transactionId;

	@Column(name = "phone_number", nullable = false, length = 20)
	private String phoneNumber;

	@Column(nullable = false)
	private long amount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Status status;

	protected OperatorDebit() {
		// required by JPA
	}

	public String getTransactionId() {
		return transactionId;
	}

	public String getPhoneNumber() {
		return phoneNumber;
	}

	public long getAmount() {
		return amount;
	}

	public Status getStatus() {
		return status;
	}

}
