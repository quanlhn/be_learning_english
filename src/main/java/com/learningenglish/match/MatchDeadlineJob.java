package com.learningenglish.match;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.matches.scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class MatchDeadlineJob {
    private static final Logger LOG = LoggerFactory.getLogger(MatchDeadlineJob.class);
    private final MatchRoomRepository rooms;
    private final MatchService service;
    private final Clock clock;
    public MatchDeadlineJob(MatchRoomRepository rooms, MatchService service, Clock clock) {
        this.rooms = rooms; this.service = service; this.clock = clock;
    }
    @Scheduled(fixedDelayString = "${app.matches.tick-delay:1000}")
    public void finishElapsedRooms() {
        for (MatchRoom room : rooms.findByStatusAndEndsAtLessThanEqualOrderByEndsAtAsc("RUNNING", clock.instant(), PageRequest.of(0, 100))) {
            try { service.finalizeIfDue(room.getId()); }
            catch (RuntimeException exception) { LOG.warn("Room completion will be retried for room {}", room.getId()); }
        }
    }
}
