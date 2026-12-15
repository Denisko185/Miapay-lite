package com.miapay.miapaylite.operator;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OperatorDebitRepository extends JpaRepository<OperatorDebit, String> {

	/**
	 * Tries to take ownership of a transaction id. Returns 1 if this call inserted the row (it is the winner),
	 * 0 if the id already existed. When another transaction is inserting the same id right now, PostgreSQL makes
	 * this statement wait until that transaction commits or rolls back, then answers accordingly.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO operator_debits (transaction_id, phone_number, amount, status)
			VALUES (:transactionId, :phoneNumber, :amount, 'PENDING')
			ON CONFLICT (transaction_id) DO NOTHING
			""", nativeQuery = true)
	int claim(@Param("transactionId") String transactionId, @Param("phoneNumber") String phoneNumber,
			@Param("amount") long amount);

	@Modifying
	@Query("UPDATE OperatorDebit d SET d.status = :status WHERE d.transactionId = :transactionId")
	int markResult(@Param("transactionId") String transactionId, @Param("status") OperatorDebit.Status status);

}
