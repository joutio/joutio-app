package com.joutio.presence.configuration;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.messaging.access.intercept.AuthorizationChannelInterceptor;
import org.springframework.security.messaging.access.intercept.MessageMatcherDelegatingAuthorizationManager;
import org.springframework.security.messaging.context.SecurityContextChannelInterceptor;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Une connexion par appareil, qui ne fait que recevoir : un joueur agit par HTTP. Le jeton et le compte sont vérifiés au CONNECT ; ensuite, la seule
 * demande acceptée est l'abonnement à ses propres files.
 */
@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfiguration implements WebSocketMessageBrokerConfigurer {

    private final JwtDecoder tokens;
    private final JwtAuthenticationConverter callers;
    private final TaskScheduler heartbeats;

    private final AccountService accounts;

    WebSocketConfiguration(JwtDecoder tokens, JwtAuthenticationConverter callers, @Lazy TaskScheduler messageBrokerTaskScheduler,
                           @Lazy AccountService accounts) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.callers = callers;
        this.heartbeats = messageBrokerTaskScheduler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Le registre est à jour avant que les autres écouteurs de connexion le lisent.
        registry.setUserRegistryOrder(Ordered.HIGHEST_PRECEDENCE);
        registry.enableSimpleBroker("/queue").setTaskScheduler(heartbeats).setHeartbeatValue(new long[] {4000, 4000});
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new TokenInterceptor(), new SecurityContextChannelInterceptor(), new AuthorizationChannelInterceptor(
                MessageMatcherDelegatingAuthorizationManager.builder()
                        .nullDestMatcher().permitAll()
                        .simpSubscribeDestMatchers("/user/queue/**").authenticated()
                        .anyMessage().denyAll()
                        .build()));
    }

    private class TokenInterceptor implements ChannelInterceptor {

        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor frame = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (frame != null && StompCommand.CONNECT.equals(frame.getCommand())) {
                String header = Objects.requireNonNullElse(frame.getFirstNativeHeader(HttpHeaders.AUTHORIZATION), "");
                var caller = callers.convert(tokens.decode(header.replaceFirst("(?i)^Bearer ", "")));
                requireActive(new AccountIdentifier(UUID.fromString(caller.getName())));
                frame.setUser(caller);
            }
            return message;
        }

        /** Le jeton reste valable après une suspension ou une suppression. */
        private void requireActive(AccountIdentifier account) {
            if (accounts.find(account).isEmpty() || accounts.suspension(account).isPresent()) {
                throw new AccessDeniedException("This account cannot connect");
            }
        }
    }
}
