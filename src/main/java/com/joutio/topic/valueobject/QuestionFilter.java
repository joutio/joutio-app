package com.joutio.topic.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.stream.Stream;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Identifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Ce qu'on cherche dans les questions ; un critère absent ne filtre rien. Chaque mot de la saisie doit figurer dans un
 * énoncé, sans accents ni casse.
 */
public record QuestionFilter(@Nullable TopicIdentifier topic, @Nullable PlayerIdentifier author, @Nullable String text,
                             @Nullable QuestionStatus status, @Nullable Boolean translated, @Nullable Boolean reported,
                             @Nullable Difficulty difficulty) implements ValueObject {

    /** Le même filtre, sur les questions de ce joueur seulement. */
    public QuestionFilter writtenBy(PlayerIdentifier player) {
        return new QuestionFilter(topic, player, text, status, translated, reported, difficulty);
    }

    /** La liste d'un atelier : sans statut, tout sauf les archivées. */
    public Specification<Question> of() {
        return status != null ? catalogue() : catalogue().and(Specification.not(is("status", QuestionStatus.ARCHIVED)));
    }

    /** Le catalogue de la console : sans statut, les archivées aussi. */
    public Specification<Question> catalogue() {
        return Specification.allOf(Stream.concat(
                Stream.of(
                        topic == null ? null : is("topic", topic),
                        author == null ? null : is("creator", author),
                        status == null ? null : is("status", status),
                        translated == null ? null : is("translated", translated),
                        reported == null ? null : reported(reported),
                        difficulty == null ? null : is("difficulty", difficulty)),
                text == null ? Stream.empty() : SearchText.words(text).map(QuestionFilter::mentions))
                .filter(it -> it != null).toList());
    }

    private static Specification<Question> is(String field, Object value) {
        return (question, query, criteria) -> criteria.equal(question.get(field), value);
    }

    private static Specification<Question> is(String field, Identifier id) {
        return (question, query, criteria) -> criteria.equal(question.get(field), Association.forId(id));
    }

    private static Specification<Question> reported(boolean reported) {
        Specification<Question> open = (question, query, criteria) -> criteria.greaterThan(question.get("openReports"), 0);
        return reported ? open : Specification.not(open);
    }

    private static Specification<Question> mentions(String word) {
        return (question, query, criteria) -> criteria.like(question.get("searchText"), "%" + word + "%");
    }
}
