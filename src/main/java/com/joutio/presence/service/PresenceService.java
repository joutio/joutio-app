package com.joutio.presence.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.presence.configuration.PresenceProperties;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/** Qui est connecté, d'après le registre des connexions de Spring. */
@Service
@RequiredArgsConstructor
public class PresenceService {

    private final SimpUserRegistry connections;
    private final VisitService visits;
    private final AccountService accounts;
    private final TaskScheduler taskScheduler;
    private final Clock clock;
    private final PresenceProperties properties;

    public boolean online(PlayerIdentifier player) {
        return connections.getUser(player.id().toString()) != null;
    }

    /** Une coupure plus courte que la grâce ne se voit pas. */
    @EventListener
    void on(SessionDisconnectEvent event) {
        if (event.getUser() == null) {
            return;
        }
        PlayerIdentifier player = new PlayerIdentifier(UUID.fromString(event.getUser().getName()));
        try {
            taskScheduler.schedule(() -> endVisitUnlessBack(player), clock.instant().plus(properties.grace()));
        } catch (TaskRejectedException serverStopping) {
            // Le serveur s'arrête et ferme lui-même les connexions : personne n'est parti, chacun se reconnectera.
        }
    }

    private void endVisitUnlessBack(PlayerIdentifier player) {
        // Un compte supprimé ne laisse pas de visite derrière lui.
        if (!online(player) && accounts.find(new AccountIdentifier(player.id())).isPresent()) {
            visits.end(player);
        }
    }
}
