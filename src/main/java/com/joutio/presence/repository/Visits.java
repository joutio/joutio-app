package com.joutio.presence.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.aggregate.Visit;
import com.joutio.presence.identifier.VisitIdentifier;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface Visits extends Repository<Visit, VisitIdentifier> {

    Visit save(Visit visit);

    void delete(Visit visit);

    Optional<Visit> findByPlayer(Association<Player, PlayerIdentifier> player);
}
