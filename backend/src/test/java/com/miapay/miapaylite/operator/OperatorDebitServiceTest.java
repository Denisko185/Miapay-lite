package com.miapay.miapaylite.operator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.miapay.miapaylite.TestData;
import com.miapay.miapaylite.TestcontainersConfiguration;
import com.miapay.miapaylite.operator.DebitResult.Status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class OperatorDebitServiceTest {

	@Autowired
	private OperatorDebitService debitService;

	@Autowired
	private OperatorAccountRepository accounts;

	@Autowired
	private AccountMovementRepository movements;

	@Autowired
	private OperatorDebitRepository debits;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void debitTakesTheMoneyAndWritesOneLedgerLine() {
		String phone = openAccount(10_000);

		DebitResult result = debitService.debit(phone, 3_000, newTransactionId());

		assertThat(result.status()).isEqualTo(Status.DEBITED);
		assertThat(balanceOf(phone)).isEqualTo(7_000);
		List<AccountMovement> ledger = movements.findByAccountId(accountId(phone));
		assertThat(ledger).hasSize(1);
		assertThat(ledger.get(0).getType()).isEqualTo(AccountMovement.Type.DEBIT);
		assertThat(ledger.get(0).getAmount()).isEqualTo(3_000);
	}

	// A bulk UPDATE skips @Version by default: this proves that "UPDATE VERSIONED" keeps the optimistic lock coherent.
	@Test
	void debitBumpsTheVersionOfTheAccount() {
		String phone = openAccount(10_000);
		long before = accounts.findByPhoneNumber(phone).orElseThrow().getVersion();

		debitService.debit(phone, 3_000, newTransactionId());

		long after = jdbc.queryForObject("SELECT version FROM operator_accounts WHERE phone_number = ?", Long.class, phone);
		assertThat(after).isEqualTo(before + 1);
	}

	@Test
	void debitingTheWholeBalanceIsAllowed() {
		String phone = openAccount(5_000);

		DebitResult result = debitService.debit(phone, 5_000, newTransactionId());

		assertThat(result.status()).isEqualTo(Status.DEBITED);
		assertThat(balanceOf(phone)).isZero();
	}

	@Test
	void insufficientFundsChangesNothingAndLeavesNoLedgerLine() {
		String phone = openAccount(1_000);
		String transactionId = newTransactionId();

		DebitResult result = debitService.debit(phone, 1_001, transactionId);

		assertThat(result.status()).isEqualTo(Status.INSUFFICIENT_FUNDS);
		assertThat(balanceOf(phone)).isEqualTo(1_000);
		assertThat(movements.findByAccountId(accountId(phone))).isEmpty();
		// ...but the refusal itself is remembered.
		assertThat(debits.findById(transactionId).orElseThrow().getStatus())
				.isEqualTo(OperatorDebit.Status.INSUFFICIENT_FUNDS);
	}

	@Test
	void replayingASuccessfulDebitDoesNotDebitTwice() {
		String phone = openAccount(10_000);
		String transactionId = newTransactionId();
		debitService.debit(phone, 3_000, transactionId);

		DebitResult replay = debitService.debit(phone, 3_000, transactionId);

		assertThat(replay.status()).isEqualTo(Status.ALREADY_DEBITED);
		assertThat(balanceOf(phone)).isEqualTo(7_000);
		assertThat(movements.findByAccountId(accountId(phone))).hasSize(1);
	}

	// The decision taken with the remembered refusal: the payment is FAILED for good, so even a topped-up
	// balance must not turn the same transaction into a success.
	@Test
	void replayingARefusedDebitStaysRefusedEvenIfTheBalanceWasToppedUp() {
		String phone = openAccount(1_000);
		String transactionId = newTransactionId();
		debitService.debit(phone, 5_000, transactionId);
		jdbc.update("UPDATE operator_accounts SET balance = 50000 WHERE phone_number = ?", phone);

		DebitResult replay = debitService.debit(phone, 5_000, transactionId);

		assertThat(replay.status()).isEqualTo(Status.INSUFFICIENT_FUNDS);
		assertThat(balanceOf(phone)).isEqualTo(50_000);
		assertThat(movements.findByAccountId(accountId(phone))).isEmpty();
	}

	@Test
	void sameTransactionIdWithAnotherAmountIsRefusedAndChangesNothing() {
		String phone = openAccount(10_000);
		String transactionId = newTransactionId();
		debitService.debit(phone, 3_000, transactionId);

		assertThatThrownBy(() -> debitService.debit(phone, 4_000, transactionId))
				.isInstanceOf(TransactionIdReusedException.class);

		assertThat(balanceOf(phone)).isEqualTo(7_000);
	}

	@Test
	void sameTransactionIdForAnotherAccountIsRefused() {
		String first = openAccount(10_000);
		String second = openAccount(10_000);
		String transactionId = newTransactionId();
		debitService.debit(first, 3_000, transactionId);

		assertThatThrownBy(() -> debitService.debit(second, 3_000, transactionId))
				.isInstanceOf(TransactionIdReusedException.class);

		assertThat(balanceOf(second)).isEqualTo(10_000);
	}

	@Test
	void unknownAccountIsRefusedAndLeavesNoTraceInTheRegister() {
		String transactionId = newTransactionId();

		assertThatThrownBy(() -> debitService.debit(TestData.uniquePhone(), 1_000, transactionId))
				.isInstanceOf(UnknownAccountException.class);

		assertThat(debits.findById(transactionId)).isEmpty();
	}

	@Test
	void nonPositiveAmountsAreRefused() {
		String phone = openAccount(10_000);

		assertThatThrownBy(() -> debitService.debit(phone, 0, newTransactionId()))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> debitService.debit(phone, -500, newTransactionId()))
				.isInstanceOf(IllegalArgumentException.class);

		assertThat(balanceOf(phone)).isEqualTo(10_000);
	}

	// Several calls for the SAME transaction at the same time: the unique key elects one winner, the others
	// wait for it and replay its outcome. Exactly one debit, whatever the interleaving.
	@RepeatedTest(10)
	void concurrentDebitsOfTheSameTransactionDebitOnce() throws Exception {
		String phone = openAccount(10_000);
		String transactionId = newTransactionId();

		List<DebitResult> results = runConcurrently(20, () -> debitService.debit(phone, 3_000, transactionId));

		assertThat(results).filteredOn(r -> r.status() == Status.DEBITED).hasSize(1);
		assertThat(results).filteredOn(r -> r.status() == Status.ALREADY_DEBITED).hasSize(19);
		assertThat(balanceOf(phone)).isEqualTo(7_000);
		assertThat(movements.findByAccountId(accountId(phone))).hasSize(1);
	}

	// Different transactions fighting for a balance that only covers three of them: the conditional UPDATE
	// must let exactly three win and keep the balance non-negative.
	@RepeatedTest(10)
	void concurrentDebitsNeverSpendMoreThanTheBalance() throws Exception {
		String phone = openAccount(100);

		List<DebitResult> results = runConcurrently(10, () -> debitService.debit(phone, 30, newTransactionId()));

		assertThat(results).filteredOn(r -> r.status() == Status.DEBITED).hasSize(3);
		assertThat(results).filteredOn(r -> r.status() == Status.INSUFFICIENT_FUNDS).hasSize(7);
		assertThat(balanceOf(phone)).isEqualTo(10);
		assertThat(movements.findByAccountId(accountId(phone))).hasSize(3);
	}

	// Runs the task on "threads" threads released at the same instant (same pattern as the registration race test).
	private static <T> List<T> runConcurrently(int threads, Callable<T> task) throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(threads);
		CountDownLatch ready = new CountDownLatch(threads);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<T>> futures = new ArrayList<>();
		for (int i = 0; i < threads; i++) {
			futures.add(executor.submit(() -> {
				ready.countDown();
				start.await();
				return task.call();
			}));
		}
		ready.await();
		start.countDown();

		List<T> results = new ArrayList<>();
		for (Future<T> future : futures) {
			// get() rethrows anything a thread threw: an unexpected exception fails the test here.
			results.add(future.get());
		}
		executor.shutdown();
		return results;
	}

	private String openAccount(long balance) {
		String phone = TestData.uniquePhone();
		accounts.save(new OperatorAccount(phone, balance));
		return phone;
	}

	private long balanceOf(String phone) {
		return jdbc.queryForObject("SELECT balance FROM operator_accounts WHERE phone_number = ?", Long.class, phone);
	}

	private UUID accountId(String phone) {
		return accounts.findByPhoneNumber(phone).orElseThrow().getId();
	}

	private static String newTransactionId() {
		return UUID.randomUUID().toString();
	}

}
