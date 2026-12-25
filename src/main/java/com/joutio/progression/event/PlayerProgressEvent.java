package com.joutio.progression.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.PlayerProgressIdentifier;
import com.joutio.progression.valueobject.Badge;
import org.jmolecules.event.types.DomainEvent;

public sealed interface PlayerProgressEvent extends DomainEvent {

    PlayerProgressIdentifier progress();

    PlayerIdentifier player();

    record BadgeEarned(PlayerProgressIdentifier progress, PlayerIdentifier player, Badge badge) implements PlayerProgressEvent {}

    /** Le badge d'assiduité bronze ouvre le style d'avatar Micah. */
    record RewardUnlocked(PlayerProgressIdentifier progress, PlayerIdentifier player) implements PlayerProgressEvent {}
}
