package com.joutio.matchmaking.service;

import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.repository.Matchmakings;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.moments.MinuteHasPassed;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class MatchmakingService {

    private static final int RATING_GAP = 400;

    private final Matchmakings matchmakings;
    private final RoomService rooms;
    private final GamePreparationService preparation;
    private final PlayerProgressService progress;
    private final BlockService blocks;
    private final TopicService topics;
    private final Clock clock;

    public MatchmakingIdentifier start(PlayerIdentifier player, TopicIdentifier topic) {
        PlayedTopic played = topics.find(topic).filter(Topic::published).map(PlayedTopic::of).orElseThrow(() ->
                new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:unavailable", "This topic cannot be played"));
        Matchmaking search = matchmakings.save(new Matchmaking(player, played, progress.of(player).getRating(), clock.instant()));
        pair(search);
        return search.getId();
    }

    public void cancel(MatchmakingIdentifier id, PlayerIdentifier player) {
        Matchmaking search = matchmakings.findById(id).orElseThrow(() ->
                new Problem(HttpStatus.NOT_FOUND, "urn:joutio:matchmaking:notFound", "La recherche " + id.id() + " n'existe pas"));
        if (!search.getPlayer().pointsTo(player)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:matchmaking:playerNotInMatchmaking", "Cette recherche est celle d'un autre joueur");
        }
        matchmakings.save(search.cancel(clock.instant()));
    }

    /** Essaie d'apparier cette recherche, ou la termine à son échéance. */
    void advance(MatchmakingIdentifier id) {
        matchmakings.findById(id).ifPresent(search -> {
            matchmakings.save(search.expire(clock.instant()));
            pair(search);
        });
    }

    @Transactional(readOnly = true)
    public Optional<Matchmaking> find(MatchmakingIdentifier id) {
        return matchmakings.findById(id);
    }

    @Transactional(readOnly = true)
    List<MatchmakingIdentifier> searching() {
        return matchmakings.findByStatus(MatchmakingStatus.SEARCHING).stream().map(Matchmaking::getId).toList();
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        matchmakings.findByStatusAndPlayer(MatchmakingStatus.SEARCHING, Association.forId(new PlayerIdentifier(event.account().id())))
                .forEach(it -> matchmakings.save(it.cancel(clock.instant())));
    }

    @ApplicationModuleListener
    void on(TopicDeleted event) {
        matchmakings.findByStatusAndTopic(MatchmakingStatus.SEARCHING, Association.forId(event.topic()))
                .forEach(it -> matchmakings.save(it.cancel(clock.instant())));
    }

    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        matchmakings.deleteEndedBefore(clock.instant().minus(Duration.ofMinutes(2)));
    }

    /** Deux essais simultanés sur la même recherche : le second trouve une version plus récente, recommence, et la voit appariée. */
    private void pair(Matchmaking search) {
        Instant now = clock.instant();
        if (!search.searching(now)) {
            return;
        }
        PlayerIdentifier player = search.getPlayer().getId();
        TopicIdentifier topic = search.getTopic().getId();
        matchmakings.findOpponents(search.getTopic(), search.getPlayer(), search.getRating(), RATING_GAP, now).stream()
                .filter(it -> !blocks.between(player, it.getPlayer().getId()) && preparation.playable(topic, List.of(player, it.getPlayer().getId())))
                .findFirst()
                .ifPresent(other -> {
                    PlayerIdentifier opponent = other.getPlayer().getId();
                    RoomIdentifier room = rooms.open(topic, RoomOrigin.MATCHMAKING, opponent, player, null);
                    matchmakings.save(other.match(player, room, now));
                    matchmakings.save(search.match(opponent, room, now));
                });
    }
}
