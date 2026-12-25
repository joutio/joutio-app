package com.joutio.identity.valueobject;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Les comptes cherchés dans la console. Le texte désigne une adresse qui le contient, un des comptes {@code named} (ceux dont le
 * pseudonyme le contient, que l'appelant a cherchés) ou un identifiant exact.
 */
public record AccountFilter(@Nullable String text, Set<AccountIdentifier> named, @Nullable AccountStatus status, boolean reportedOnly)
        implements ValueObject {

    private static final Pattern IDENTIFIER = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    public AccountFilter {
        text = text == null || text.isBlank() ? null : text.strip();
        named = Set.copyOf(named);
    }

    /** Un statut se juge à l'instant {@code now}. */
    public Specification<Account> of(Instant now) {
        return (account, query, criteria) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (text != null) {
                predicates.add(matches(account, criteria, text));
            }
            if (status != null) {
                Predicate deleted = criteria.isNotNull(account.get("deletedAt"));
                Predicate suspended = criteria.exists(suspensions(account, query, criteria, now));
                predicates.add(switch (status) {
                    case DELETED -> deleted;
                    case SUSPENDED -> criteria.and(deleted.not(), suspended);
                    case ACTIVE -> criteria.and(deleted.not(), suspended.not());
                });
            }
            if (reportedOnly) {
                predicates.add(criteria.greaterThan(account.get("totalReports"), 0));
            }
            return criteria.and(predicates);
        };
    }

    private Predicate matches(Root<Account> account, CriteriaBuilder criteria, String text) {
        String pattern = "%" + text.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        List<Predicate> any = new ArrayList<>();
        any.add(criteria.like(account.get("email").get("email"), pattern, '\\'));
        List<AccountIdentifier> ids = new ArrayList<>(named);
        if (IDENTIFIER.matcher(text).matches()) {
            ids.add(new AccountIdentifier(UUID.fromString(text)));
        }
        if (!ids.isEmpty()) {
            any.add(account.get("id").in(ids));
        }
        return criteria.or(any);
    }

    /** Ses suspensions en cours. */
    private static Subquery<Integer> suspensions(Root<Account> account, CriteriaQuery<?> query, CriteriaBuilder criteria, Instant now) {
        Subquery<Integer> found = query.subquery(Integer.class);
        Join<Object, Object> suspension = found.correlate(account).join("suspensions");
        return found.select(criteria.literal(1)).where(
                criteria.isNull(suspension.get("reinstatedAt")),
                criteria.or(criteria.isNull(suspension.get("until")), criteria.greaterThan(suspension.<Instant>get("until"), now)));
    }
}
