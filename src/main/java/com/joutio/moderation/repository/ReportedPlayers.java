package com.joutio.moderation.repository;

import com.joutio.moderation.aggregate.ReportedPlayer;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ReportedPlayers extends Repository<ReportedPlayer, ReportedPlayerIdentifier> {

    ReportedPlayer save(ReportedPlayer reported);

    void delete(ReportedPlayer reported);

    Optional<ReportedPlayer> findById(ReportedPlayerIdentifier id);

    Optional<ReportedPlayer> findByPlayer(Association<Player, PlayerIdentifier> player);

    @Query("select distinct p from ReportedPlayer p join p.reports r where r.reporter = :reporter")
    List<ReportedPlayer> findByReporter(Association<Player, PlayerIdentifier> reporter);

    @Query("select count(r) from ReportedPlayer p join p.reports r where r.status = :status")
    long countReports(ReportStatus status);
}
