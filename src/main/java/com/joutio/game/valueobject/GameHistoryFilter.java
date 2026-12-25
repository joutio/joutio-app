package com.joutio.game.valueobject;

import com.joutio.game.aggregate.Game;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.stream.Stream;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Identifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/** Ce qu'un joueur cherche dans ses parties ; un critère absent ne filtre rien. */
public record GameHistoryFilter(@Nullable TopicIdentifier topic, @Nullable PlayerIdentifier opponent, @Nullable Boolean human,
                                @Nullable GameOutcome outcome) implements ValueObject {

    public static final GameHistoryFilter ALL = new GameHistoryFilter(null, null, null, null);

    public Specification<Game> of(PlayerIdentifier player) {
        return Specification.allOf(Stream.of(
                played(player),
                topic == null ? null : is("topic", topic),
                opponent == null ? null : played(opponent),
                human == null ? null : human ? isNull("bot") : Specification.not(isNull("bot")),
                outcome == null ? null : switch (outcome) {
                    case IN_PROGRESS -> status(GameStatus.IN_PROGRESS);
                    case CANCELLED -> status(GameStatus.CANCELED);
                    case DRAW -> status(GameStatus.FINISHED).and(isNull("winner"));
                    case WIN -> status(GameStatus.FINISHED).and(is("winner", player));
                    case LOSS -> status(GameStatus.FINISHED).and(Specification.not(isNull("winner"))).and(Specification.not(is("winner", player)));
                }).filter(it -> it != null).toList());
    }

    /** Les meilleurs scores de ce joueur d'abord, quelle que soit sa place ; la page demandée ne porte alors aucun tri. */
    public static Specification<Game> bestScoreFirst(PlayerIdentifier player) {
        return (game, query, criteria) -> {
            if (query.getResultType() != Long.class) {
                query.orderBy(
                        criteria.desc(criteria.selectCase()
                                .when(criteria.equal(game.get("first"), Association.forId(player)), game.get("firstScore"))
                                .otherwise(game.get("secondScore"))),
                        criteria.desc(game.get("createdAt")));
            }
            return criteria.conjunction();
        };
    }

    private static Specification<Game> played(PlayerIdentifier player) {
        return is("first", player).or(is("second", player));
    }

    private static Specification<Game> status(GameStatus status) {
        return (game, query, criteria) -> criteria.equal(game.get("status"), status);
    }

    private static Specification<Game> isNull(String field) {
        return (game, query, criteria) -> criteria.isNull(game.get(field));
    }

    private static Specification<Game> is(String field, Identifier id) {
        return (game, query, criteria) -> criteria.equal(game.get(field), Association.forId(id));
    }
}
