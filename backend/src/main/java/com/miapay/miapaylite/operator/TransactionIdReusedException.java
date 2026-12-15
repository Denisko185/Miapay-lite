package com.miapay.miapaylite.operator;

// The same transaction id came back with another phone number or amount: a caller bug, never a legitimate replay.
public class TransactionIdReusedException extends RuntimeException {

	public TransactionIdReusedException(String transactionId) {
		super("Transaction id already used for a different debit: " + transactionId);
	}

}
