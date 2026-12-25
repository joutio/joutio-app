package com.joutio.matchmaking.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.GameFixtures;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchmakingTests {

    static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    final Matchmaking search = new Matchmaking(new PlayerIdentifier(UUID.randomUUID()), GameFixtures.played(new TopicIdentifier(UUID.randomUUID())), 200, NOW);

    @Test
    void aSearchLastsTenSeconds() {
        assertThat(search.searching(NOW.plusMillis(9_999))).isTrue();
        assertThat(search.expire(NOW.plusMillis(9_999)).getStatus()).isEqualTo(MatchmakingStatus.SEARCHING);
        assertThat(search.searching(NOW.plusSeconds(10))).isFalse();
        assertThat(search.expire(NOW.plusSeconds(10)).getStatus()).isEqualTo(MatchmakingStatus.EXPIRED);
    }

    @Test
    void anEndedSearchIgnoresCancelAndExpiry() {
        search.match(new PlayerIdentifier(UUID.randomUUID()), new RoomIdentifier(UUID.randomUUID()), NOW);
        search.cancel(NOW).expire(NOW.plusSeconds(20));
        assertThat(search.getStatus()).isEqualTo(MatchmakingStatus.COMPLETED);
    }
}
