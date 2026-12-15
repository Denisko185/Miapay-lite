package com.miapay.miapaylite.operator;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// One line of the ledger: money that really moved. Never updated, never deleted.
@Entity
@Table(name = "account_movements")
public class AccountMovement {

	public enum Type {
		DEBIT,
		CREDIT
	}

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(name = "account_id", nullable = false, updatable = false)
	private UUID accountId;

	@Column(name = "transaction_id", nullable = false, updatable = false, length = 64)
	private String transactionId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false, length = 10)
	private Type type;

	// Integer FCFA, always positive: the direction is carried by the type.
	@Column(nullable = false, updatable = false)
	private long amount;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	protected AccountMovement() {
		// required by JPA
	}

	public AccountMovement(UUID accountId, String transactionId, Type type, long amount) {
		this.accountId = accountId;
		this.transactionId = transactionId;
		this.type = type;
		this.amount = amount;
	}

	public UUID getId() {
		return id;
	}

	public UUID getAccountId() {
		return accountId;
	}

	public String getTransactionId() {
		return transactionId;
	}

	public Type getType() {
		return type;
	}

	public long getAmount() {
		return amount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
