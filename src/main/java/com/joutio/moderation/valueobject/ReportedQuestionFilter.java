package com.joutio.moderation.valueobject;

import com.joutio.moderation.aggregate.ReportedQuestion;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.identifier.QuestionIdentifier;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.data.jpa.domain.Specification;

/**
 * La file du staff : les questions à traiter, qui ont un signalement ouvert, ou celles dont tous les signalements sont clos
 * ({@code closed}). Seules celles qui existent encore ({@code existing}) y sont.
 */
public record ReportedQuestionFilter(boolean closed, ReportSort sort, Set<QuestionIdentifier> existing) implements ValueObject {

    /** « Les plus signalées » compte ce que la file montre : les signalements ouverts, ou tous une fois traités. */
    public Specification<ReportedQuestion> matching() {
        return (root, query, criteria) -> {
            if (existing.isEmpty()) {
                return criteria.disjunction();
            }
            Subquery<Long> open = count(root, query, criteria, true);
            if (query.getResultType() == ReportedQuestion.class) {
                Subquery<Instant> last = query.subquery(Instant.class);
                last.select(criteria.greatest(last.correlate(root).join("reports").<Instant>get("reportedAt")));
                Order unique = criteria.asc(root.get("id").get("id"));
                query.orderBy(sort == ReportSort.MOST_REPORTS
                        ? List.of(criteria.desc(closed ? count(root, query, criteria, false) : open), criteria.desc(last), unique)
                        : List.of(criteria.desc(last), unique));
            }
            Predicate state = closed
                    ? criteria.and(criteria.isNotEmpty(root.get("reports")), criteria.equal(open, 0L))
                    : criteria.greaterThan(open, 0L);
            return criteria.and(state, root.get("question")
                    .in(existing.stream().map(Association::<Question, QuestionIdentifier>forId).toList()));
        };
    }

    private static Subquery<Long> count(Root<ReportedQuestion> root, CriteriaQuery<?> query, CriteriaBuilder criteria, boolean openOnly) {
        Subquery<Long> count = query.subquery(Long.class);
        var reports = count.correlate(root).join("reports");
        count.select(criteria.count(reports));
        return openOnly ? count.where(criteria.equal(reports.get("status"), ReportStatus.OPEN)) : count;
    }
}
