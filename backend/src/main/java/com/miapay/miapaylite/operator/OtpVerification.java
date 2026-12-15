package com.miapay.miapaylite.operator;

/**
 * Outcome of {@link OperatorPort#verifyOtp}.
 *
 * @param status       what happened
 * @param attemptsLeft wrong guesses still allowed (0 once the code is blocked, consumed or expired)
 */
public record OtpVerification(Status status, int attemptsLeft) {

	public enum Status {
		/** Right code: the OTP is now consumed and cannot be used again. */
		VALID,
		/** Wrong code: one attempt was used. */
		INVALID,
		/** The OTP is past its 2-minute lifetime. */
		EXPIRED,
		/** The maximum number of attempts was reached: the OTP is blocked. */
		TOO_MANY_ATTEMPTS,
		/** The OTP was already consumed by an earlier successful verification. */
		ALREADY_CONSUMED,
		/** No OTP was ever issued for this transaction. */
		NOT_FOUND
	}

}
