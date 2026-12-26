package com.joutio.presence.event;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à la connexion d'un joueur : publié hors transaction, une connexion vit en mémoire. */
public sealed interface ConnectionEvent extends DomainEvent {

    PlayerIdentifier player();

    /** Plus aucune connexion : la grâce commence. */
    record PlayerDisconnected(PlayerIdentifier player) implements ConnectionEvent {}

    /** De retour avant la fin de la grâce. */
    record PlayerReconnected(PlayerIdentifier player) implements ConnectionEvent {}
}
