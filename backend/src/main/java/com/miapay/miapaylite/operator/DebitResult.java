package com.miapay.miapaylite.operator;

/**
 * Outcome of {@link OperatorPort#debit}. A business refusal is a normal result, not an exception.
 */
public record DebitResult(Status status) {

	public enum Status {
		/** The money has just left the account. */
		DEBITED,
		/** This transaction was already debited: the call is a replay and changed nothing. */
		ALREADY_DEBITED,
		/** The balance is lower than the amount: nothing was debited. */
		INSUFFICIENT_FUNDS
	}

}
