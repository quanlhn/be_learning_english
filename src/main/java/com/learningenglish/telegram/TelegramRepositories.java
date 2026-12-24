package com.learningenglish.telegram;

import java.time.Instant;
import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;

interface TelegramGuardRepository extends JpaRepository<TelegramGuard,Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select g from TelegramGuard g where g.id=1")
    TelegramGuard acquire();
}
interface TelegramLinkRepository extends JpaRepository<TelegramLink,UUID> {
    Optional<TelegramLink> findByTelegramUserId(Long user);
}
interface TelegramLinkTokenRepository extends JpaRepository<TelegramLinkToken,String> {
    List<TelegramLinkToken> findByAccountIdAndConsumedFalse(UUID owner);
}
interface TelegramScheduleRepository extends JpaRepository<TelegramSchedule,UUID> {
    List<TelegramSchedule> findByEnabledTrueAndNextRunAtLessThanEqualOrderByNextRunAtAsc(Instant at, Pageable page);
}
interface TelegramDeliveryRepository extends JpaRepository<TelegramDelivery,UUID> {
    Page<TelegramDelivery> findByAccountIdOrderByCreatedAtDescIdDesc(UUID owner, Pageable page);
    Optional<TelegramDelivery> findByIdAndAccountId(UUID id, UUID owner);
    List<TelegramDelivery> findByAccountIdAndStatusIn(UUID owner, Collection<String> statuses);
    List<TelegramDelivery> findByAccountIdAndGenerationAndStatusInOrderByCreatedAtDescIdDesc(UUID owner, UUID generation, Collection<String> statuses, Pageable page);
    List<TelegramDelivery> findByAccountIdAndCreatedAtGreaterThanEqualOrderByCreatedAtDescIdDesc(UUID owner, Instant from);
    List<TelegramDelivery> findByRemindAtLessThanEqualOrderByRemindAtAsc(Instant at, Pageable page);
    List<TelegramDelivery> findByAccountIdAndRemindAtLessThanEqualOrderByCreatedAtAsc(UUID owner, Instant at);
    boolean existsByAccountIdAndScheduledAt(UUID owner, Instant slot);
    @Query("select distinct s.questionVersionId from LearningSubmission s where s.accountId=:owner")
    List<UUID> answeredOnWeb(UUID owner);
    @Query("select d.gradedAt as gradedAt, d.resultJson as resultJson from TelegramDelivery d where d.accountId=:owner and d.status='GRADED'")
    List<GradedRow> graded(UUID owner);
    interface GradedRow { Instant getGradedAt(); String getResultJson(); }
}
interface TelegramOutgoingRepository extends JpaRepository<TelegramOutgoing,UUID> {
    List<TelegramOutgoing> findByStatusAndAvailableAtLessThanEqualOrderByAvailableAtAscIdAsc(String status, Instant at, Pageable page);
    List<TelegramOutgoing> findByStatusAndClaimedAtLessThan(String status, Instant at);
    List<TelegramOutgoing> findByDeliveryId(UUID delivery);
    List<TelegramOutgoing> findByDeliveryIdIn(Collection<UUID> deliveries);
    List<TelegramOutgoing> findByChatIdAndStatusOrderByAvailableAtAscIdAsc(long chat, String status);
    long countByAccountIdAndMethodNotAndAvailableAtGreaterThanAndAvailableAtLessThanEqual(UUID owner, String method, Instant from, Instant to);
    List<TelegramOutgoing> findByStatusAndReasonStartingWithOrderByAvailableAtAscIdAsc(String status, String reason);
    List<TelegramOutgoing> findByAccountIdAndStatus(UUID owner, String status);
    Optional<TelegramOutgoing> findByChatIdAndMessageId(long chat, long message);
}
interface TelegramUpdateReceiptRepository extends JpaRepository<TelegramUpdateReceipt,Long> { }
