package com.miapay.miapaylite.operator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OperatorDebitService {

	private static final int MAX_TRANSACTION_ID_LENGTH = 64;

	private final OperatorAccountRepository accounts;
	private final OperatorDebitRepository debits;
	private final AccountMovementRepository movements;

	public OperatorDebitService(OperatorAccountRepository accounts, OperatorDebitRepository debits,
			AccountMovementRepository movements) {
		this.accounts = accounts;
		this.debits = debits;
		this.movements = movements;
	}

	/**
	 * Debits once per transaction id, whatever the number of calls or their concurrency.
	 *
	 * <p>Everything runs in ONE transaction, in this order:
	 * <ol>
	 * <li>claim the transaction id (INSERT ... ON CONFLICT DO NOTHING): the unique key elects one winner;</li>
	 * <li>the winner does the conditional debit, writes the ledger line and records the outcome;</li>
	 * <li>a loser waits for the winner to commit, then replays the recorded outcome without touching the balance.</li>
	 * </ol>
	 * If anything fails, the whole transaction rolls back, claim included: nothing is half-done.
	 */
	@Transactional
	public DebitResult debit(String phoneNumber, long amount, String transactionId) {
		if (amount <= 0) {
			throw new IllegalArgumentException("Amount must be strictly positive: " + amount);
		}
		if (transactionId == null || transactionId.isBlank() || transactionId.length() > MAX_TRANSACTION_ID_LENGTH) {
			throw new IllegalArgumentException("Transaction id must be 1 to " + MAX_TRANSACTION_ID_LENGTH + " characters");
		}

		// Looked up before the claim: an unknown account must leave no trace in the register.
		OperatorAccount account = accounts.findByPhoneNumber(phoneNumber)
				.orElseThrow(() -> new UnknownAccountException(phoneNumber));

		if (debits.claim(transactionId, phoneNumber, amount) == 0) {
			return replay(phoneNumber, amount, transactionId);
		}

		// We are the winner. The check and the subtraction are a single statement, so the balance cannot go negative.
		if (accounts.debitIfEnough(phoneNumber, amount) == 1) {
			movements.save(new AccountMovement(account.getId(), transactionId, AccountMovement.Type.DEBIT, amount));
			debits.markResult(transactionId, OperatorDebit.Status.DEBITED);
			return new DebitResult(DebitResult.Status.DEBITED);
		}
		// Remembered: a replay answers INSUFFICIENT_FUNDS again, even if the balance has been topped up since.
		debits.markResult(transactionId, OperatorDebit.Status.INSUFFICIENT_FUNDS);
		return new DebitResult(DebitResult.Status.INSUFFICIENT_FUNDS);
	}

	private DebitResult replay(String phoneNumber, long amount, String transactionId) {
		OperatorDebit previous = debits.findById(transactionId)
				.orElseThrow(() -> new IllegalStateException("Claimed transaction not found: " + transactionId));

		// Same id, different request: not a replay, refuse instead of answering with an unrelated outcome.
		if (!previous.getPhoneNumber().equals(phoneNumber) || previous.getAmount() != amount) {
			throw new TransactionIdReusedException(transactionId);
		}

		return switch (previous.getStatus()) {
			case DEBITED -> new DebitResult(DebitResult.Status.ALREADY_DEBITED);
			case INSUFFICIENT_FUNDS -> new DebitResult(DebitResult.Status.INSUFFICIENT_FUNDS);
			// The claiming transaction has committed, so it has necessarily set a final status.
			case PENDING -> throw new IllegalStateException("Committed debit still pending: " + transactionId);
		};
	}

}
