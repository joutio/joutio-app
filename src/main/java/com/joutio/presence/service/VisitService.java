package com.joutio.presence.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.aggregate.Visit;
import com.joutio.presence.repository.Visits;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** Deux appareils fermés au même instant achèvent la même visite : le second recommence et la retrouve. */
@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class VisitService {

    private final Visits visits;
    private final Clock clock;

    void end(PlayerIdentifier player) {
        Instant now = clock.instant();
        visits.save(visits.findByPlayer(Association.forId(player)).orElseGet(() -> new Visit(player, now)).end(now));
    }

    @Transactional(readOnly = true)
    public Optional<Instant> lastSeenAt(PlayerIdentifier player) {
        return visits.findByPlayer(Association.forId(player)).map(Visit::getLastSeenAt);
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        visits.findByPlayer(Association.forId(new PlayerIdentifier(event.account().id()))).ifPresent(visits::delete);
    }
}
