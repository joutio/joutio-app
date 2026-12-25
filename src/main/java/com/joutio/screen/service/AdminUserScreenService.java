package com.joutio.screen.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.AccountFilter;
import com.joutio.identity.valueobject.AccountStatus;
import com.joutio.moderation.aggregate.ReportedPlayer;
import com.joutio.moderation.entity.PlayerReport;
import com.joutio.moderation.service.PlayerReportService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.AdminProfileItem;
import com.joutio.screen.view.AdminUser;
import com.joutio.screen.view.AdminUserDossier;
import com.joutio.screen.view.AdminUserReportItem;
import com.joutio.screen.view.AdminUserRow;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.UserPremium;
import com.joutio.screen.view.UserReport;
import com.joutio.screen.view.UserSuspension;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.SearchResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

/** Les comptes dans la console : le catalogue, les plus récents d'abord, et le dossier d'un compte. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AdminUserScreenService {

    /** Le nombre de joueurs qu'une recherche par pseudonyme retient. */
    private static final int PSEUDONYM_MATCHES = 100;

    private final AccountService accounts;
    private final PlayerService players;
    private final PlayerReportService reports;
    private final PlayerCardService cards;
    private final Clock clock;

    public SearchResponse<AdminUserRow> users(@Nullable String text, @Nullable AccountStatus status, boolean reportedOnly, int page, int size) {
        Set<AccountIdentifier> named = text == null || text.isBlank() ? Set.of() : players.named(text, PSEUDONYM_MATCHES).stream()
                .map(it -> new AccountIdentifier(it.id()))
                .collect(Collectors.toSet());
        Page<Account> found = accounts.search(new AccountFilter(text, named, status, reportedOnly),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<PlayerIdentifier, PlayerCard> shown = cards.of(found.stream().map(it -> new PlayerIdentifier(it.getId().id())).toList());
        Instant now = clock.instant();
        return SearchResponse.of(found, account ->
                new AdminUserRow(AdminUser.of(account, now), shown.get(new PlayerIdentifier(account.getId().id()))));
    }

    public AdminUserDossier dossier(PlayerIdentifier id) {
        Account account = accounts.findAny(new AccountIdentifier(id.id()))
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:user:notFound", "This account does not exist"));
        Instant now = clock.instant();
        ReportedPlayer reported = reports.find(id).orElse(null);
        List<PlayerReport> received = reported == null ? List.of() : reported.newestFirst();
        Map<PlayerIdentifier, PlayerCard> shown = cards.of(Stream.concat(Stream.of(id), received.stream().map(it -> it.getReporter().getId()))
                .distinct()
                .toList());
        AdminProfileItem profile = players.find(id).map(player -> profile(player, shown.get(id))).orElse(null);
        return new AdminUserDossier(AdminUser.of(account, now),
                account.suspension(now).map(UserSuspension::of).orElse(null),
                account.getPremiums().stream().filter(it -> it.active(now)).findFirst().map(UserPremium::of).orElse(null),
                account.premium(now).isPresent(),
                profile,
                account.getSuspensions().stream().map(UserSuspension::of).toList(),
                account.getPremiums().stream().map(UserPremium::of).toList(),
                received.stream()
                        .map(report -> new AdminUserReportItem(report(reported, report), shown.get(report.getReporter().getId())))
                        .toList());
    }

    private static AdminProfileItem profile(Player player, PlayerCard card) {
        return new AdminProfileItem(card,
                player.getBio() == null ? null : player.getBio().bio(),
                player.getCountry() == null ? null : player.getCountry().country(),
                player.getBanner() == null ? null : player.getBanner().bannerUrl());
    }

    private static UserReport report(ReportedPlayer reported, PlayerReport report) {
        return new UserReport(report.getId(), reported.getId(), reported.getPlayer().getId(), report.getReporter().getId(),
                report.getReasons(), report.getComment(), report.getContext(),
                report.getGame() == null ? null : report.getGame().getId(),
                report.getReportedPseudonym() == null ? "" : report.getReportedPseudonym(),
                report.getStatus(), report.getReportedAt(),
                report.getReviewedBy() == null ? null : report.getReviewedBy().getId(), report.getReviewedAt(), report.getNote());
    }
}
