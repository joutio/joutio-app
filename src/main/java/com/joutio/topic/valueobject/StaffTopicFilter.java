package com.joutio.topic.valueobject;

import com.joutio.topic.aggregate.Topic;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Ce que le staff cherche dans tous les sujets, brouillons compris ; un critère absent ne filtre rien. Chaque mot de la
 * saisie figure dans un nom, sans accents ni casse.
 */
public record StaffTopicFilter(String text, Set<TopicCategory> categories, @Nullable Boolean official, @Nullable TopicStatus status,
                               @Nullable Boolean closed) implements ValueObject {

    public StaffTopicFilter {
        categories = Set.copyOf(categories);
    }

    /** L'ordre est posé ici, comme dans {@link TopicFilter} : le nombre d'abonnés n'est pas un champ du sujet. */
    public Specification<Topic> of(StaffTopicOrder order) {
        return (topic, query, criteria) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!categories.isEmpty()) {
                predicates.add(topic.get("category").in(categories));
            }
            if (official != null) {
                predicates.add(criteria.equal(topic.get("official"), official));
            }
            if (status != null) {
                predicates.add(criteria.equal(topic.get("status"), status));
            }
            if (closed != null) {
                predicates.add(criteria.equal(topic.get("closed"), closed));
            }
            SearchText.words(text).forEach(word -> predicates.add(criteria.like(topic.get("searchText"), "%" + word + "%")));
            if (query.getResultType() == Topic.class) {
                query.orderBy(criteria.desc(ordered(order, topic, query, criteria)), criteria.asc(topic.get("id").get("id")));
            }
            return criteria.and(predicates);
        };
    }

    private static Expression<?> ordered(StaffTopicOrder order, Root<Topic> topic, CriteriaQuery<?> query, CriteriaBuilder criteria) {
        return switch (order) {
            case UPDATED -> topic.get("updatedAt");
            case POPULAR -> TopicFilter.followers(topic, query, criteria);
            case MOST_PLAYED -> topic.get("plays");
            case RECENT -> topic.get("createdAt");
        };
    }
}
