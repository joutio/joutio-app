package com.joutio.player.repository;

import com.joutio.player.aggregate.Follow;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.FollowIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface Follows extends Repository<Follow, FollowIdentifier> {

    Follow save(Follow follow);

    void delete(Follow follow);

    Optional<Follow> findByFollowerAndFollowed(Association<Player, PlayerIdentifier> follower, Association<Player, PlayerIdentifier> followed);

    List<Follow> findByFollower(Association<Player, PlayerIdentifier> follower);

    Page<Follow> findByFollower(Association<Player, PlayerIdentifier> follower, Pageable page);

    Page<Follow> findByFollowed(Association<Player, PlayerIdentifier> followed, Pageable page);

    long countByFollower(Association<Player, PlayerIdentifier> follower);

    long countByFollowed(Association<Player, PlayerIdentifier> followed);

    @Modifying
    @Query("delete from Follow f where f.follower = :player or f.followed = :player")
    void deleteAllOf(Association<Player, PlayerIdentifier> player);
}
