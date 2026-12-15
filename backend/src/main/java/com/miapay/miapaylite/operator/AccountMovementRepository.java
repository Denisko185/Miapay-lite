package com.miapay.miapaylite.operator;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountMovementRepository extends JpaRepository<AccountMovement, UUID> {

	List<AccountMovement> findByAccountId(UUID accountId);

}
