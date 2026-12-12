package com.avicare.assistant.confirm;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Store of ephemeral server-side confirm claims (V32). */
public interface PendingActionRepository extends JpaRepository<PendingAction, Long> {

  Optional<PendingAction> findByClaimId(String claimId);

  /** Claims whose TTL has elapsed — swept by the scheduled cleanup. */
  List<PendingAction> findByExpiresAtBefore(LocalDateTime cutoff);

  /** Erasure of an account (ADR-008: no FK, so nothing cascades here). Returns rows deleted. */
  @Modifying
  @Query("DELETE FROM PendingAction a WHERE a.userId = :userId")
  int purgeByUserId(@Param("userId") Long userId);

  /** Erasure of a farm (ADR-008: no FK, so nothing cascades here). Returns rows deleted. */
  @Modifying
  @Query("DELETE FROM PendingAction a WHERE a.farmId = :farmId")
  int purgeByFarmId(@Param("farmId") Long farmId);
}
