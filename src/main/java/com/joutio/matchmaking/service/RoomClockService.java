package com.joutio.matchmaking.service;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.MinuteHasPassed;
import org.springframework.scheduling.TaskScheduler;

/** Chaque minute, chaque salon échu expire dans son propre fil. */
@Service
@RequiredArgsConstructor
class RoomClockService {

    private final RoomService rooms;
    private final TaskScheduler taskScheduler;

    @DomainEventHandler
    void on(MinuteHasPassed event) {
        rooms.overdue().forEach(it -> taskScheduler.schedule(() -> rooms.expire(it), Instant.now()));
    }
}
