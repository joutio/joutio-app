package com.joutio.presence.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountSignedOut;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.presence.configuration.PresenceProperties;
import java.time.Clock;
import java.time.Instant;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.simp.user.SimpSession;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.socket.messaging.SessionConnectedEvent;

/** Ferme les connexions qui n'ont plus lieu d'être : jeton expiré, compte suspendu, supprimé ou déconnecté. */
@Service
class ConnectionService {

    private final SimpUserRegistry connections;
    private final MessageChannel outbound;
    private final TaskScheduler taskScheduler;
    private final Clock clock;
    private final PresenceProperties properties;

    ConnectionService(SimpUserRegistry connections, @Lazy @Qualifier("clientOutboundChannel") MessageChannel outbound,
                      TaskScheduler taskScheduler, Clock clock, PresenceProperties properties) {
        this.connections = connections;
        this.outbound = outbound;
        this.taskScheduler = taskScheduler;
        this.clock = clock;
        this.properties = properties;
    }

    /** La connexion ne survit pas au jeton qui l'a ouverte : le client revient avec un jeton neuf. */
    @EventListener
    void on(SessionConnectedEvent event) {
        if (event.getUser() instanceof JwtAuthenticationToken caller && caller.getToken().getExpiresAt() instanceof Instant expiry) {
            String session = StompHeaderAccessor.wrap(event.getMessage()).getSessionId();
            taskScheduler.schedule(() -> close(session), expiry);
        }
    }

    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(AccountSuspended event) {
        closeAll(event.account());
    }

    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(AccountDeleted event) {
        closeAll(event.account());
    }

    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(AccountSignedOut event) {
        closeAll(event.account());
    }

    /** Un instant après : les signaux du même changement partent d'abord, et l'app apprend pourquoi. */
    private void closeAll(AccountIdentifier account) {
        taskScheduler.schedule(() -> {
            SimpUser user = connections.getUser(account.id().toString());
            if (user != null) {
                user.getSessions().stream().map(SimpSession::getId).forEach(this::close);
            }
        }, clock.instant().plus(properties.closingDelay()));
    }

    /** Spring ferme la connexion après une trame {@code ERROR}. */
    private void close(String session) {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.ERROR);
        frame.setSessionId(session);
        frame.setMessage("This connection is over");
        outbound.send(MessageBuilder.createMessage(new byte[0], frame.getMessageHeaders()));
    }
}
