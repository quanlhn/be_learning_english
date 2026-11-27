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
}
interface TelegramOutgoingRepository extends JpaRepository<TelegramOutgoing,UUID> {
    List<TelegramOutgoing> findByStatusAndAvailableAtLessThanEqualOrderByAvailableAtAscIdAsc(String status, Instant at, Pageable page);
    List<TelegramOutgoing> findByStatusAndClaimedAtLessThan(String status, Instant at);
    List<TelegramOutgoing> findByDeliveryId(UUID delivery);
    List<TelegramOutgoing> findByAccountIdAndStatus(UUID owner, String status);
    Optional<TelegramOutgoing> findByChatIdAndMessageId(long chat, long message);
}
interface TelegramUpdateReceiptRepository extends JpaRepository<TelegramUpdateReceipt,Long> { }
