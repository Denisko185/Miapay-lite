package com.miapay.miapaylite.operator;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "operator_accounts")
public class OperatorAccount {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	// The account is identified by the phone number (E.164), like at a real operator:
	// the operator module knows nothing about our users and does not depend on the auth module.
	@Column(name = "phone_number", nullable = false, unique = true, length = 20)
	private String phoneNumber;

	// Integer FCFA, never a floating-point number.
	@Column(nullable = false)
	private long balance;

	@Version
	private long version;

	protected OperatorAccount() {
		// required by JPA
	}

	public OperatorAccount(String phoneNumber, long balance) {
		this.phoneNumber = phoneNumber;
		this.balance = balance;
	}

	public UUID getId() {
		return id;
	}

	public String getPhoneNumber() {
		return phoneNumber;
	}

	public long getBalance() {
		return balance;
	}

	public long getVersion() {
		return version;
	}

}
