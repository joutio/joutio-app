package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.entity.Round;
import com.joutio.game.event.GameEvent;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.presence.event.ConnectionEvent;
import com.joutio.presence.service.PresenceService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.service.LockerService;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.DuelScreen;
import com.joutio.screen.view.DuelState;
import com.joutio.screen.view.EquippedTitleItem;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.service.TopicService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Ce qu'un joueur voit de son duel. Une relecture par HTTP coûterait un aller-retour à chaque étape : l'état entier est donc poussé
 * aux deux joueurs, sur {@code /user/queue/games}.
 */
@Service
@RequiredArgsConstructor
public class DuelScreenService {

    private final SimpMessagingTemplate messages;
    private final GameService games;
    private final PlayerService players;
    private final TopicService topics;
    private final DuelPlayerService duelPlayers;
    private final LockerService lockers;
    private final PresenceService presence;

    /** L'arène, lue par HTTP à son ouverture et à la reprise ; ensuite seul son état est poussé. */
    @Transactional(readOnly = true)
    public DuelScreen of(PlayerIdentifier me, GameIdentifier id) {
        Game game = games.find(id).filter(it -> it.players().contains(me))
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:game:notFound", "Unknown game"));
        PlayerIdentifier opponent = opponentOf(game, me);
        Map<PlayerIdentifier, DuelPlayerCard> cards = duelPlayers.cards(game.players());
        Language language = languageOf(me);
        List<String> images = game.getRounds().stream().map(Round::getImageUrl).filter(Objects::nonNull).toList();
        return new DuelScreen(game.getId(), TopicItem.of(game.playedTopic(), language),
                cards.get(me), cards.get(opponent), title(me, language), title(opponent, language), game.getBot(), images,
                state(game, me, language));
    }

    /** Le titre porté, dans la langue du lecteur ; son sujet manque s'il n'existe plus. */
    private @Nullable EquippedTitleItem title(PlayerIdentifier player, Language language) {
        return lockers.find(player).flatMap(Locker::title)
                .map(title -> new EquippedTitleItem(topics.find(title.topic()).map(topic -> TopicItem.of(topic, language)).orElse(null),
                        title.topic(), title.tier()))
                .orElse(null);
    }

    @Async
    @TransactionalEventListener
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    void on(GameEvent event) {
        games.find(event.game()).ifPresent(game -> event.players().forEach(player -> push(game, player)));
    }

    /** Une connexion n'est pas une transaction : l'écouteur s'exécute sans en attendre une. */
    @Async
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    void on(ConnectionEvent event) {
        games.inProgress(event.player()).stream()
                .filter(game -> game.getBot() == null)
                .forEach(game -> push(game, opponentOf(game, event.player())));
    }

    private void push(Game game, PlayerIdentifier reader) {
        messages.convertAndSendToUser(reader.id().toString(), "/queue/games", state(game, reader, languageOf(reader)));
    }

    private DuelState state(Game game, PlayerIdentifier reader, Language language) {
        Instant opponentForfeitAt = game.getStatus() == GameStatus.IN_PROGRESS
                ? presence.leavesAt(opponentOf(game, reader)).orElse(null)
                : null;
        return DuelState.of(game, reader, language, opponentForfeitAt);
    }

    private static PlayerIdentifier opponentOf(Game game, PlayerIdentifier player) {
        return game.players().stream().filter(it -> !it.equals(player)).findFirst().orElseThrow();
    }

    /** Le bot n'a pas de profil : personne ne lit ce qu'on lui envoie. */
    private Language languageOf(PlayerIdentifier player) {
        return players.find(player).map(Player::getLanguage).orElse(Language.FR);
    }
}
