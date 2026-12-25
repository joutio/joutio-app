package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.PremiumItem;
import com.joutio.screen.view.SessionScreen;
import com.joutio.shared.valueobject.Language;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** L'entrée dans l'application. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SessionScreenService {

    private final PlayerService players;
    private final AccountService accounts;
    private final PlayerCardService cards;
    private final Clock clock;

    public SessionScreen session(PlayerIdentifier me) {
        return new SessionScreen(
                cards.of(List.of(me)).get(me),
                players.find(me).map(Player::getLanguage).orElse(Language.FR),
                accounts.find(new AccountIdentifier(me.id()))
                        .flatMap(account -> account.premium(clock.instant()))
                        .map(premium -> new PremiumItem(premium.getUntil()))
                        .orElse(null));
    }
}
