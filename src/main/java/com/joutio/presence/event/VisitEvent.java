package com.joutio.presence.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.identifier.VisitIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à la visite d'un joueur. */
public sealed interface VisitEvent extends DomainEvent {

    VisitIdentifier visit();

    PlayerIdentifier player();

    record PlayerWentOffline(VisitIdentifier visit, PlayerIdentifier player, Instant at) implements VisitEvent {}
}
