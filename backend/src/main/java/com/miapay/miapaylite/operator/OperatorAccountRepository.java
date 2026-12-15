package com.miapay.miapaylite.operator;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OperatorAccountRepository extends JpaRepository<OperatorAccount, UUID> {

	Optional<OperatorAccount> findByPhoneNumber(String phoneNumber);

	/**
	 * Atomic conditional debit: the check and the subtraction are one SQL statement, so two concurrent debits
	 * can never both spend the same money. Returns 1 if debited, 0 if the balance was too low.
	 * "versioned" also bumps the @Version column, which a bulk update would otherwise skip.
	 */
	@Modifying
	@Query("UPDATE VERSIONED OperatorAccount a SET a.balance = a.balance - :amount "
			+ "WHERE a.phoneNumber = :phoneNumber AND a.balance >= :amount")
	int debitIfEnough(@Param("phoneNumber") String phoneNumber, @Param("amount") long amount);

}
