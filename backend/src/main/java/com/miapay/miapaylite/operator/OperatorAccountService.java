package com.miapay.miapaylite.operator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OperatorAccountService {

	private final OperatorAccountRepository accounts;

	public OperatorAccountService(OperatorAccountRepository accounts) {
		this.accounts = accounts;
	}

	// MANDATORY: joins the caller's transaction, so the account is rolled back with the user.
	@Transactional(propagation = Propagation.MANDATORY)
	public OperatorAccount openAccount(String phoneNumber, long initialBalance) {
		return accounts.save(new OperatorAccount(phoneNumber, initialBalance));
	}

	// Every user gets an account at registration, so a missing one is an internal inconsistency, not a 404.
	public long balanceOf(String phoneNumber) {
		return accounts.findByPhoneNumber(phoneNumber)
				.orElseThrow(() -> new IllegalStateException("No operator account for phone number " + phoneNumber))
				.getBalance();
	}

}
