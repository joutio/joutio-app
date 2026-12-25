package com.joutio.presence.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.identifier.VisitIdentifier;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** La dernière visite d'un joueur : elle s'achève quand plus aucun de ses appareils n'est connecté depuis la fin de la grâce. */
@Getter
public class Visit extends AbstractAggregateRoot<Visit> implements AggregateRoot<Visit, VisitIdentifier> {

    private final VisitIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private Instant lastSeenAt;
    private @Version Long version;

    public Visit(PlayerIdentifier player, Instant now) {
        this.id = new VisitIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.lastSeenAt = now;
    }

    public Visit end(Instant now) {
        lastSeenAt = now;
        registerEvent(new PlayerWentOffline(id, player.getId(), now));
        return this;
    }
}
