package com.miapay.miapaylite.operator;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OperatorAccountRepository extends JpaRepository<OperatorAccount, UUID> {

	Optional<OperatorAccount> findByPhoneNumber(String phoneNumber);

}
