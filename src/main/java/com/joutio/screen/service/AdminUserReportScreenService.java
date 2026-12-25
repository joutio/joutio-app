package com.joutio.screen.service;

import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.jspecify.annotations.Nullable;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Map;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.identity.aggregate.Account;
import com.joutio.identity.service.AccountService;
import com.joutio.moderation.service.PlayerReportService;
import com.joutio.moderation.valueobject.ReportQueue;
import com.joutio.moderation.valueobject.ReportSort;
import com.joutio.screen.view.AdminUser;
import com.joutio.screen.view.AdminUserRow;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.UserReportStats;
import java.time.Clock;
import java.time.Instant;
import org.springframework.data.domain.Page;

/** Les joueurs signalés dans la console : la file, groupée par joueur, et les compteurs. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AdminUserReportScreenService {

    private final AccountService accounts;
    private final PlayerReportService reports;
    private final DuelPlayerService cards;
    private final Clock clock;

    public SearchResponse<AdminUserRow> queue(ReportQueue queue, ReportSort sort, boolean suspendedOnly, int page, int size) {
        String order = sort == ReportSort.MOST_REPORTS ? "openReports" : "lastReportedAt";
        Page<Account> found = accounts.reported(queue == ReportQueue.ALL, suspendedOnly,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, order)));
        Map<PlayerIdentifier, DuelPlayerCard> players = cards.cards(found.stream().map(it -> new PlayerIdentifier(it.getId().id())).toList());
        Instant now = clock.instant();
        return SearchResponse.of(found, account -> {
            PlayerIdentifier id = new PlayerIdentifier(account.getId().id());
            DuelPlayerCard card = players.get(id);
            return new AdminUserRow(AdminUser.of(account, now), card == null ? null : card.player());
        });
    }

    public UserReportStats stats() {
        return new UserReportStats(reports.openReports(), accounts.countWithOpenReports(), accounts.countSuspended());
    }
}
