package com.joutio.screen.service;

import com.joutio.game.service.GameService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.service.PresenceService;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.PlayerRowItem;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Les lignes d'une liste de joueurs, avec leur présence. Un joueur sans profil est omis. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PlayerRowService {

    private final PlayerCardService cards;
    private final PresenceService presence;
    private final GameService games;

    public List<PlayerRowItem> of(List<PlayerIdentifier> players) {
        Map<PlayerIdentifier, PlayerCard> byId = cards.of(players);
        Set<PlayerIdentifier> playing = games.playing(players);
        return players.stream()
                .filter(byId::containsKey)
                .map(player -> new PlayerRowItem(byId.get(player), presenceOf(player, playing)))
                .toList();
    }

    public PlayerRowItem.Presence presence(PlayerIdentifier player) {
        return presenceOf(player, games.playing(List.of(player)));
    }

    private PlayerRowItem.Presence presenceOf(PlayerIdentifier player, Set<PlayerIdentifier> playing) {
        if (!presence.online(player)) {
            return PlayerRowItem.Presence.OFFLINE;
        }
        return playing.contains(player) ? PlayerRowItem.Presence.IN_GAME : PlayerRowItem.Presence.ONLINE;
    }
}
