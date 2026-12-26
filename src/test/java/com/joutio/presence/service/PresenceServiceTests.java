package com.joutio.presence.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import com.joutio.identity.service.AccountService;
import com.joutio.presence.configuration.PresenceProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

class PresenceServiceTests {

    @Test
    void nobodyLeavesBecauseTheServerStops() {
        TaskScheduler stopping = mock();
        VisitService visits = mock();
        given(stopping.schedule(any(), any(Instant.class))).willThrow(new TaskRejectedException("arrêt"));
        var presence = new PresenceService(mock(SimpUserRegistry.class), visits, mock(AccountService.class), stopping, Clock.systemUTC(),
                new PresenceProperties(Duration.ofSeconds(10), Duration.ofSeconds(1)),
                mock(ApplicationEventPublisher.class));
        var ada = new UsernamePasswordAuthenticationToken(UUID.randomUUID().toString(), "");

        assertThatCode(() -> presence.on(new SessionDisconnectEvent(this, MessageBuilder.withPayload(new byte[0]).build(), "session",
                CloseStatus.GOING_AWAY, ada))).doesNotThrowAnyException();
        then(visits).shouldHaveNoInteractions();
    }
}
