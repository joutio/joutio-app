package com.joutio.presence.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.presence.configuration.PresenceProperties;
import com.joutio.presence.event.ConnectionEvent.PlayerDisconnected;
import com.joutio.presence.event.ConnectionEvent.PlayerReconnected;
import java.security.Principal;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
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
    private final ApplicationEventPublisher events;

    /** Pour chaque joueur sans connexion dont la grâce court : l'instant où elle s'achève. */
    private final Map<PlayerIdentifier, Instant> departures = new ConcurrentHashMap<>();

    public boolean online(PlayerIdentifier player) {
        return connections.getUser(player.id().toString()) != null;
    }

    /** Quand ce joueur, sans connexion, sera considéré comme parti ; vide s'il est connecté ou déjà parti. */
    public Optional<Instant> leavesAt(PlayerIdentifier player) {
        return Optional.ofNullable(departures.get(player));
    }

    /** Une coupure plus courte que la grâce ne se voit pas. */
    @EventListener
    void on(SessionDisconnectEvent event) {
        Principal user = event.getUser();
        if (user == null) {
            return;
        }
        PlayerIdentifier player = player(user);
        if (online(player)) {
            return;
        }
        Instant leavesAt = clock.instant().plus(properties.grace());
        departures.put(player, leavesAt);
        try {
            taskScheduler.schedule(() -> endVisitUnlessBack(player, leavesAt), leavesAt);
            events.publishEvent(new PlayerDisconnected(player));
        } catch (TaskRejectedException serverStopping) {
            // Le serveur s'arrête et ferme lui-même les connexions : personne n'est parti, chacun se reconnectera.
        }
    }

    @EventListener
    void on(SessionConnectedEvent event) {
        Principal user = event.getUser();
        if (user == null) {
            return;
        }
        PlayerIdentifier player = player(user);
        if (departures.remove(player) != null) {
            events.publishEvent(new PlayerReconnected(player));
        }
    }

    /** Seule la dernière coupure compte : une échéance remplacée ou annulée ne fait rien. */
    private void endVisitUnlessBack(PlayerIdentifier player, Instant leavesAt) {
        // Un compte supprimé ne laisse pas de visite derrière lui.
        if (departures.remove(player, leavesAt) && !online(player) && accounts.find(new AccountIdentifier(player.id())).isPresent()) {
            visits.end(player);
        }
    }

    private static PlayerIdentifier player(Principal user) {
        return new PlayerIdentifier(UUID.fromString(user.getName()));
    }
}
