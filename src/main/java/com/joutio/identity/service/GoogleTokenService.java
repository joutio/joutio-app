package com.joutio.identity.service;

import com.joutio.identity.configuration.IdentityProperties;
import com.joutio.identity.valueobject.Email;
import com.joutio.shared.exception.Problem;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.util.StringUtils;

/** Le jeton d'identité que le SDK Google de l'app mobile remet : signature, émetteur, destinataire, échéance, adresse vérifiée. */
@Service
public class GoogleTokenService {

    private static final Set<String> ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final NimbusJwtDecoder decoder;

    GoogleTokenService(IdentityProperties identity, ClientRegistrationRepository clients, RestTemplateBuilder http) {
        String client = clients.findByRegistrationId("google").getClientId();
        this.decoder = NimbusJwtDecoder.withJwkSetUri(identity.social().googleKeys())
                .restOperations(http.connectTimeout(Duration.ofSeconds(3)).readTimeout(Duration.ofSeconds(5)).build())
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(),
                new JwtClaimValidator<Object>(JwtClaimNames.ISS, issuer -> issuer != null && ISSUERS.contains(issuer.toString())),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, audiences -> audiences != null && audiences.contains(client)),
                new JwtClaimValidator<Object>("email_verified", verified -> verified != null && Boolean.parseBoolean(verified.toString()))));
    }

    /** L'adresse que Google garantit. */
    public Email verify(String idToken) {
        Jwt token;
        try {
            token = decoder.decode(idToken);
        } catch (BadJwtException forged) {
            throw invalid();
        } catch (JwtException unreachable) {
            throw new Problem(HttpStatus.SERVICE_UNAVAILABLE, "urn:joutio:auth:googleUnavailable", "Google sign-in is unavailable");
        }
        String email = token.getClaimAsString("email");
        if (!StringUtils.hasText(email)) {
            throw invalid();
        }
        return new Email(email);
    }

    private static Problem invalid() {
        return new Problem(HttpStatus.UNAUTHORIZED, "urn:joutio:auth:invalidGoogleToken", "This Google token is not valid");
    }
}
