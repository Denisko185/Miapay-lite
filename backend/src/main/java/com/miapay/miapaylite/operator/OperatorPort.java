package com.miapay.miapaylite.operator;

/**
 * The only door to the mobile operator. Callers never touch operator entities or repositories.
 *
 * <p>Written as if it already crossed the network (project 3): only primitives and records go in and out,
 * and nothing assumes the caller's transaction. Accounts are identified by phone number (E.164, for example
 * {@code +22507000000}), the way a real operator does; the operator knows nothing about our users.
 * Amounts are integer FCFA.
 */
public interface OperatorPort {

	/** Current balance of the account owning this phone number. */
	long balanceOf(String phoneNumber);

	/**
	 * Takes {@code amount} out of the account, once per {@code transactionId}.
	 * Replaying the same transaction never debits twice (it answers {@link DebitResult.Status#ALREADY_DEBITED}).
	 */
	DebitResult debit(String phoneNumber, long amount, String transactionId);

	/**
	 * Generates a 6-digit OTP bound to {@code transactionId} and "sends" it to the buyer
	 * (simulated: the message lands in the operator inbox). The merchant and the amount only
	 * feed the message text. The code itself is never returned to the caller.
	 *
	 * <p>At most one OTP per transaction: asking again for the same {@code transactionId} is refused, never
	 * regenerated, otherwise a new code would reset the 3-attempt counter and weaken the limit.
	 */
	void issueOtp(String buyerPhoneNumber, String merchantPhoneNumber, long amount, String transactionId);

	/**
	 * Checks the code for this transaction. A {@link OtpVerification.Status#VALID} answer consumes the OTP
	 * atomically: among concurrent calls with the right code, exactly one gets VALID.
	 */
	OtpVerification verifyOtp(String buyerPhoneNumber, String transactionId, String code);

}
