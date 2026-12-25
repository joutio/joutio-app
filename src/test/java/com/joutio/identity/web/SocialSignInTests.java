package com.joutio.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SuspensionReason;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

/** Google, Facebook et les outils d'exploitation, contre un faux fournisseur. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SocialSignInTests {

    static final String GOOGLE = "google-client";
    static final String FACEBOOK = "facebook-app";
    static final RSAKey KEY = key("fake");

    /** Ce que le faux fournisseur répond ; « down » le met en panne. */
    static volatile boolean down;
    static volatile int graphStatus = 200;
    static volatile @Nullable String facebookEmail;
    static volatile boolean googleVerified = true;
    static volatile String idToken = "";
    static volatile String profile = "{}";
    static volatile String debugToken = "{}";
    static HttpServer provider;

    @Autowired MockMvcTester mvc;
    @Autowired AccountService accounts;
    @Autowired JdbcClient jdbc;

    final String email = UUID.randomUUID() + "@load.joutio.test";

    @DynamicPropertySource
    static void fakeProviders(DynamicPropertyRegistry properties) throws IOException {
        provider = HttpServer.create(new InetSocketAddress(0), 0);
        provider.createContext("/", call -> {
            String path = call.getRequestURI().getPath();
            String body = switch (path) {
                case "/keys" -> new JWKSet(KEY.toPublicJWK()).toString();
                case "/token" -> JsonMapper.shared().writeValueAsString(Map.of("access_token", "a", "token_type", "Bearer", "expires_in", 300,
                        "id_token", idToken, "scope", "openid profile email"));
                case "/profile", "/graph/me" -> profile;
                case "/graph/debug_token" -> debugToken;
                default -> "{}";
            };
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            // Facebook annonce son JSON en text/javascript.
            call.getResponseHeaders().add("Content-Type", path.startsWith("/graph") ? "text/javascript" : "application/json");
            int status = down ? 500 : path.startsWith("/graph") ? graphStatus : 200;
            call.sendResponseHeaders(status, status == 500 ? -1 : bytes.length);
            if (status != 500) {
                call.getResponseBody().write(bytes);
            }
            call.close();
        });
        provider.start();
        String url = "http://localhost:" + provider.getAddress().getPort();
        properties.add("joutio.identity.social.google-keys", () -> url + "/keys");
        properties.add("joutio.identity.social.facebook-keys", () -> url + "/keys");
        properties.add("joutio.identity.social.facebook-graph", () -> url + "/graph");
        properties.add("spring.security.oauth2.client.registration.google.client-id", () -> GOOGLE);
        properties.add("spring.security.oauth2.client.registration.facebook.client-id", () -> FACEBOOK);
        properties.add("spring.security.oauth2.client.provider.google.token-uri", () -> url + "/token");
        properties.add("spring.security.oauth2.client.provider.google.jwk-set-uri", () -> url + "/keys");
        properties.add("spring.security.oauth2.client.provider.google.user-info-uri", () -> url + "/profile");
        properties.add("spring.security.oauth2.client.provider.facebook.token-uri", () -> url + "/token");
        properties.add("spring.security.oauth2.client.provider.facebook.user-info-uri", () -> url + "/profile");
    }

    @AfterAll
    static void stop() {
        provider.stop(0);
    }

    @BeforeEach
    void up() {
        down = false;
        graphStatus = 200;
        facebookEmail = null;
        googleVerified = true;
    }

    @Test
    void aNewGoogleUserGetsAnAccount() {
        MvcTestResult answer = google(google().build());
        assertThat(answer).hasStatusOk().bodyJson().extractingPath("$.actions").asArray().containsExactly("BIRTH_DATE", "TERMS");
        assertThat(providers()).containsExactly("GOOGLE");
    }

    @Test
    void theSameEmailLinksTheProviderToTheAccount() {
        AccountIdentifier known = accounts.enter(new Email(email), null);
        assertThat(google(google().build())).hasStatusOk().bodyJson().extractingPath("$.userId").isEqualTo(known.id().toString());
        assertThat(facebook(Map.of("idToken", token(facebookClaims().build()), "nonce", "n"))).hasStatusOk()
                .bodyJson().extractingPath("$.userId").isEqualTo(known.id().toString());
        assertThat(providers()).containsExactlyInAnyOrder("GOOGLE", "FACEBOOK");
    }

    @Test
    void anAdmittedPlayerReceivesTheirTokens() {
        String signIn = "/api/auth/mobile/sign-ins/" + read(google(google().build()), "$.signInId");
        put(signIn + "/birth-date", Map.of("birthDate", "1990-06-15"));
        put(signIn + "/terms", Map.of("version", "2026-11-15"));
        assertThat(google(google().build())).hasStatusOk().bodyJson().extractingPath("$.tokens.accessToken").isNotNull();
    }

    @Test
    void aForgedOrExpiredTokenIsRefused() {
        Instant past = Instant.now().minusSeconds(600);
        List<String> forged = List.of(
                token(google().issuedAt(past).expiresAt(past.plusSeconds(60)).build()),
                token(google().audience(List.of("another-app")).build()),
                token(google().issuer("https://evil.example").build()),
                token(google().claim("email_verified", false).build()),
                token(google().claims(claims -> claims.remove("email")).build()),
                token(key("fake"), google().build()),
                "not-a-token");
        forged.forEach(token -> refused(post("/api/auth/mobile/login-with-google", Map.of("idToken", token)), HttpStatus.UNAUTHORIZED, "invalidGoogleToken"));
        List<Map<String, String>> facebook = List.of(
                Map.of("idToken", token(facebookClaims().build()), "nonce", "another"),
                Map.of("idToken", token(facebookClaims().build())),
                Map.of("idToken", token(facebookClaims().audience(List.of("another-app")).build()), "nonce", "n"),
                Map.of("idToken", token(facebookClaims().issuer("https://evil.example").build()), "nonce", "n"),
                Map.of("idToken", token(facebookClaims().issuedAt(past).expiresAt(past.plusSeconds(60)).build()), "nonce", "n"),
                Map.of());
        facebook.forEach(body -> refused(facebook(body), HttpStatus.UNAUTHORIZED, "invalidFacebookToken"));
        profile = json(Map.of("id", "fb-1", "email", email));
        for (String debug : List.of(json(Map.of("data", Map.of("is_valid", false, "app_id", FACEBOOK, "user_id", "fb-1"))),
                json(Map.of("data", Map.of("is_valid", true, "app_id", "another-app", "user_id", "fb-1"))),
                json(Map.of("data", Map.of("is_valid", true, "app_id", FACEBOOK, "user_id", "another-user"))),
                json(Map.of("error", Map.of("message", "Invalid OAuth access token"))))) {
            debugToken = debug;
            refused(facebook(Map.of("accessToken", "a")), HttpStatus.UNAUTHORIZED, "invalidFacebookToken");
        }
    }

    @Test
    void aTokenFacebookRejectsIsRefused() {
        graphStatus = 400;
        refused(facebook(Map.of("accessToken", "a")), HttpStatus.UNAUTHORIZED, "invalidFacebookToken");
    }

    @Test
    void aFacebookUserEntersFromTheWeb() {
        facebookEmail = email;
        assertThat(back("facebook", new MockHttpSession()).getResponse().getRedirectedUrl()).startsWith("http://localhost:5175/login?social=success&signInId=");
        assertThat(providers()).containsExactly("FACEBOOK");
    }

    @Test
    void anAndroidAccessTokenIsCheckedByFacebook() {
        debugToken = json(Map.of("data", Map.of("is_valid", true, "app_id", FACEBOOK, "user_id", "fb-1")));
        profile = json(Map.of("id", "fb-1", "email", email));
        assertThat(facebook(Map.of("accessToken", "a"))).hasStatusOk().bodyJson().extractingPath("$.email").isEqualTo(email);
    }

    @Test
    void anUnavailableProviderAnswers503() {
        down = true;
        // Une clé inconnue oblige à relire les clés du fournisseur.
        RSAKey unknown = key("unknown");
        refused(post("/api/auth/mobile/login-with-google", Map.of("idToken", token(unknown, google().build()))),
                HttpStatus.SERVICE_UNAVAILABLE, "googleUnavailable");
        refused(facebook(Map.of("idToken", token(unknown, facebookClaims().build()), "nonce", "n")), HttpStatus.SERVICE_UNAVAILABLE, "facebookUnavailable");
        refused(facebook(Map.of("accessToken", "a")), HttpStatus.SERVICE_UNAVAILABLE, "facebookUnavailable");
    }

    @Test
    void aFacebookAccountWithoutEmailIsRefused() {
        refused(facebook(Map.of("idToken", token(facebookClaims().claims(claims -> claims.remove("email")).build()), "nonce", "n")),
                HttpStatus.UNPROCESSABLE_CONTENT, "facebookEmailMissing");
        debugToken = json(Map.of("data", Map.of("is_valid", true, "app_id", FACEBOOK, "user_id", "fb-1")));
        profile = json(Map.of("id", "fb-1", "name", "Ada"));
        refused(facebook(Map.of("accessToken", "a")), HttpStatus.UNPROCESSABLE_CONTENT, "facebookEmailMissing");
        assertThat(back("facebook", new MockHttpSession())).hasRedirectedUrl("http://localhost:5175/login?error");
    }

    @Test
    void aSuspendedAccountDoesNotEnter() {
        accounts.suspend(accounts.enter(new Email(email), null), SuspensionReason.SPAM, null, null, Account.SYSTEM);
        assertThat(google(google().build())).hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.suspensionReason").isEqualTo("SPAM");
        MockHttpSession session = new MockHttpSession();
        MvcTestResult web = back("google", session);
        assertThat(web).hasRedirectedUrl("http://localhost:5175/login?error");
        assertThat(session.isInvalid()).isTrue();
        MockHttpSession tool = new MockHttpSession();
        assertThat(mvc.get().uri("/sign-in/google").session(tool).exchange()).hasRedirectedUrl("/oauth2/authorization/google");
        assertThat(back("google", tool)).hasRedirectedUrl("/sign-in?error=account_suspended");
        assertThat(post("/api/auth/web/request-login-code", Map.of("email", email))).hasStatus(HttpStatus.ACCEPTED);
        assertThat(post("/api/auth/tools/login-with-code", Map.of("email", email, "code", "424242"))).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void theWebLeavesForTheProvider() {
        for (String name : List.of("google", "facebook")) {
            assertThat(mvc.get().uri("/api/auth/web/start-" + name + "-login").exchange())
                    .hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/oauth2/authorization/" + name);
        }
        String facebook = mvc.get().uri("/oauth2/authorization/facebook").exchange().getResponse().getRedirectedUrl();
        assertThat(facebook).startsWith("https://www.facebook.com/v26.0/dialog/oauth").contains("client_id=" + FACEBOOK);
    }

    @Test
    void aMissingBirthDateSendsBackToTheWebWithItsSignIn() {
        MockHttpSession session = new MockHttpSession();
        MvcTestResult back = back("google", session);
        String location = back.getResponse().getRedirectedUrl();
        assertThat(location).startsWith("http://localhost:5175/login?social=success&signInId=");
        assertThat(session.isInvalid()).isTrue();
        String signIn = "/api/auth/web/sign-ins/" + location.substring(location.lastIndexOf('=') + 1);
        put(signIn + "/birth-date", Map.of("birthDate", "1990-06-15"));
        assertThat(put(signIn + "/terms", Map.of("version", "2026-11-15"))).hasStatusOk();
        MockHttpSession admitted = new MockHttpSession();
        MvcTestResult again = back("google", admitted);
        assertThat(again).hasRedirectedUrl("http://localhost:5175/login?social=success");
        assertThat(mvc.post().uri("/api/auth/web/resume").session((MockHttpSession) again.getRequest().getSession(false)).exchange())
                .hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("GRANTED");
    }

    @Test
    void aGoogleAddressThatIsNotVerifiedDoesNotEnter() {
        googleVerified = false;
        MockHttpSession session = new MockHttpSession();
        assertThat(back("google", session)).hasRedirectedUrl("http://localhost:5175/login?error");
        assertThat(session.isInvalid()).isTrue();
        MockHttpSession tool = new MockHttpSession();
        mvc.get().uri("/sign-in/google").session(tool).exchange();
        assertThat(back("google", tool)).hasRedirectedUrl("/sign-in?error=oauth2");
        assertThat(providers()).isEmpty();
    }

    @Test
    void aToolWithoutSessionGoesToTheSignInPage() {
        for (String client : List.of("console", "grafana", "argocd")) {
            MvcTestResult sent = authorize(client, new MockHttpSession());
            assertThat(sent.getResponse().getRedirectedUrl()).endsWith("/sign-in");
        }
        assertThat(authorize("web", new MockHttpSession())).hasRedirectedUrl("http://localhost:5175/login");
        assertThat(mvc.get().uri("/sign-in").exchange()).hasStatusOk().hasContentTypeCompatibleWith(MediaType.TEXT_HTML);
        assertThat(mvc.get().uri("/favicon.svg").exchange()).hasStatusOk();
        assertThat(mvc.get().uri("/sign-in/continue").exchange()).hasRedirectedUrl("/sign-in?signedIn");
    }

    @Test
    void aToolIgnoresPlayerActions() throws Exception {
        for (String client : List.of("console", "grafana", "argocd")) {
            String address = UUID.randomUUID() + "@load.joutio.test";
            accounts.grantStaff(accounts.enter(new Email(address), null));
            MockHttpSession session = new MockHttpSession();
            authorize(client, session);
            MvcTestResult tokens = exchange(client, withCode(address, session));
            assertThat(tokens).hasStatusOk();
            assertThat(renew(client, read(tokens, "$.refresh_token"))).hasStatusOk();
            Integer lifetime = read(tokens, "$.expires_in");
            assertThat(lifetime).isBetween(client.equals("console") ? 3590 : 14390, client.equals("console") ? 3600 : 14400);
        }
    }

    @Test
    void aGoogleSignInFromTheToolsPageResumesTheAuthorization() throws Exception {
        accounts.grantStaff(accounts.enter(new Email(email), null));
        MockHttpSession session = new MockHttpSession();
        authorize("console", session);
        mvc.get().uri("/sign-in/google").session(session).exchange();
        MvcTestResult back = back("google", session);
        assertThat(back).hasRedirectedUrl("/sign-in/continue");
        assertThat(exchange("console", resume((MockHttpSession) back.getRequest().getSession(false)))).hasStatusOk();
    }

    @Test
    void aToolGivesNoTokenToAPlayer() throws Exception {
        for (String client : List.of("console", "grafana", "argocd")) {
            MockHttpSession session = new MockHttpSession();
            authorize(client, session);
            assertThat(exchange(client, withCode(UUID.randomUUID() + "@load.joutio.test", session)))
                    .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.error").isEqualTo("invalid_grant");
        }
    }

    @Test
    void aRevokedStaffAccountLosesTheToolsAndTheAdministrationAtOnce() throws Exception {
        AccountIdentifier account = accounts.enter(new Email(email), null);
        accounts.grantStaff(account);
        MockHttpSession session = new MockHttpSession();
        authorize("console", session);
        MvcTestResult tokens = exchange("console", withCode(email, session));
        accounts.revokeStaff(account);
        assertThat(mvc.get().uri("/api/admin/nothing").header(HttpHeaders.AUTHORIZATION, "Bearer " + read(tokens, "$.access_token")).exchange())
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(renew("console", read(tokens, "$.refresh_token"))).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aStaffTokenCarriesTheAdminRole() throws Exception {
        accounts.grantStaff(accounts.enter(new Email(email), null));
        MockHttpSession session = new MockHttpSession();
        authorize("console", session);
        MvcTestResult tokens = exchange("console", withCode(email, session));
        String access = read(tokens, "$.access_token");
        String claims = new String(Base64.getUrlDecoder().decode(access.split("\\.")[1]), StandardCharsets.UTF_8);
        List<String> roles = JsonPath.read(claims, "$.roles");
        assertThat(roles).containsExactly("ROLE_USER", "ROLE_ADMIN");
        assertThat(mvc.get().uri("/api/admin/nothing").header(HttpHeaders.AUTHORIZATION, "Bearer " + access).exchange()).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/connect/logout?id_token_hint={token}&post_logout_redirect_uri={back}", read(tokens, "$.id_token"),
                "http://localhost:5174").session(session).exchange()).hasRedirectedUrl("http://localhost:5174");
    }

    static RSAKey key(String id) {
        try {
            return new RSAKeyGenerator(2048).keyID(id + "-key").generate();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String token(JwtClaimsSet claims) {
        return token(KEY, claims);
    }

    static String token(RSAKey key, JwtClaimsSet claims) {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.getKeyID()).build(), claims)).getTokenValue();
    }

    JwtClaimsSet.Builder claims(String issuer, String audience) {
        return JwtClaimsSet.builder().issuer(issuer).subject("sub-1").audience(List.of(audience)).issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300)).claim("email", email);
    }

    JwtClaimsSet.Builder google() {
        return claims("https://accounts.google.com", GOOGLE).claim("email_verified", true);
    }

    JwtClaimsSet.Builder facebookClaims() {
        return claims("https://www.facebook.com", FACEBOOK).claim("nonce", "n");
    }

    MvcTestResult google(JwtClaimsSet claims) {
        return post("/api/auth/mobile/login-with-google", Map.of("idToken", token(claims)));
    }

    MvcTestResult facebook(Map<String, ?> body) {
        return post("/api/auth/mobile/login-with-facebook", body);
    }

    List<String> providers() {
        return jdbc.sql("select p.providers from account_providers p join account a on a.id = p.account_id where a.email = ?")
                .param(email).query(String.class).list();
    }

    /** Le navigateur part chez le fournisseur, puis en revient avec un code. */
    MvcTestResult back(String name, MockHttpSession session) {
        MvcTestResult leaving = mvc.get().uri("/oauth2/authorization/" + name).session(session).exchange();
        var query = UriComponentsBuilder.fromUriString(leaving.getResponse().getRedirectedUrl()).build().getQueryParams();
        String nonce = query.getFirst("nonce");
        if (name.equals("google")) {
            idToken = token(google().claim("nonce", nonce).claim("email_verified", googleVerified).build());
            profile = json(Map.of("sub", "sub-1", "email", email));
        } else {
            profile = json(facebookEmail == null ? Map.of("id", "fb-1", "name", "Ada") : Map.of("id", "fb-1", "email", facebookEmail));
        }
        String state = java.net.URLDecoder.decode(query.getFirst("state"), StandardCharsets.UTF_8);
        return mvc.get().uri("/login/oauth2/code/" + name).param("code", "c").param("state", state).session(session).exchange();
    }

    static String challenge() throws Exception {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(MessageDigest.getInstance("SHA-256").digest("v".repeat(64).getBytes(StandardCharsets.US_ASCII)));
    }

    static String redirectUri(String client) {
        return switch (client) {
            case "console" -> "http://localhost:5174/callback";
            case "grafana" -> "http://localhost:3000/login/generic_oauth";
            case "argocd" -> "http://localhost:8080/auth/callback";
            default -> "http://localhost:5175/callback";
        };
    }

    MvcTestResult authorize(String client, MockHttpSession session) {
        try {
            URI uri = UriComponentsBuilder.fromPath("/oauth2/authorize").queryParam("response_type", "code").queryParam("client_id", client)
                    .queryParam("redirect_uri", redirectUri(client)).queryParam("scope", "openid profile email").queryParam("state", "s")
                    .queryParam("code_challenge", challenge()).queryParam("code_challenge_method", "S256").build().encode().toUri();
            return mvc.get().uri(uri).session(session).accept(MediaType.TEXT_HTML).exchange();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** La page /sign-in : un code par e-mail, puis la reprise de l'autorisation. Rend le code d'autorisation. */
    String withCode(String address, MockHttpSession session) {
        assertThat(post("/api/auth/web/request-login-code", Map.of("email", address))).hasStatus(HttpStatus.ACCEPTED);
        MvcTestResult entered = mvc.post().uri("/api/auth/tools/login-with-code").session(session).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", address, "code", "424242"))).exchange();
        assertThat(entered).hasStatus(HttpStatus.NO_CONTENT);
        return resume(session);
    }

    String resume(MockHttpSession session) {
        String saved = mvc.get().uri("/sign-in/continue").session(session).exchange().getResponse().getRedirectedUrl();
        MvcTestResult granted = mvc.get().uri(URI.create(saved)).session(session).accept(MediaType.TEXT_HTML).exchange();
        return UriComponentsBuilder.fromUriString(granted.getResponse().getRedirectedUrl()).build().getQueryParams().getFirst("code");
    }

    MvcTestResult exchange(String client, String code) {
        var request = mvc.post().uri("/oauth2/token").param("grant_type", "authorization_code").param("code", code)
                .param("redirect_uri", redirectUri(client)).param("code_verifier", "v".repeat(64));
        return (client.equals("console") ? request.param("client_id", client) : request.header(HttpHeaders.AUTHORIZATION, basic(client))).exchange();
    }

    MvcTestResult renew(String client, String refreshToken) {
        var request = mvc.post().uri("/oauth2/token").param("grant_type", "refresh_token").param("refresh_token", refreshToken);
        return (client.equals("console") ? request.param("client_id", client) : request.header(HttpHeaders.AUTHORIZATION, basic(client))).exchange();
    }

    static String basic(String client) {
        return "Basic " + Base64.getEncoder().encodeToString((client + ":" + client + "-secret").getBytes(StandardCharsets.UTF_8));
    }

    MvcTestResult post(String path, Map<String, ?> body) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json(body)).exchange();
    }

    MvcTestResult put(String path, Map<String, ?> body) {
        return mvc.put().uri(path).contentType(MediaType.APPLICATION_JSON).content(json(body)).exchange();
    }

    static void refused(MvcTestResult answer, HttpStatus status, String code) {
        assertThat(answer).hasStatus(status).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:auth:" + code);
    }

    static String json(Map<String, ?> body) {
        return JsonMapper.shared().writeValueAsString(body);
    }

    static <T> T read(MvcTestResult result, String path) {
        try {
            return JsonPath.read(result.getResponse().getContentAsString(), path);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
