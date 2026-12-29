package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.io.UnsupportedEncodingException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;

/** Modération › Sujets : le staff trouve tous les sujets, brouillons compris. */
class ModerationTopicsScreenTests extends ScreenTestSupport {

    PlayerIdentifier staff;

    @BeforeEach
    void aStaffMember() {
        staff = player();
        accounts.grantStaff(new AccountIdentifier(staff.id()));
    }

    @Test
    void theStaffSeesEveryTopicTheLatestChangeFirst() throws Exception {
        PlayerIdentifier ada = player("Ada_" + UUID.randomUUID().toString().substring(0, 6));
        TopicIdentifier rome = topic("Rome", "HISTORY", "PUBLISHED", ada.id(), 0, Instant.now());
        TopicIdentifier draft = topic("Brouillon", "HISTORY", "DRAFT", UUID.randomUUID(), 0, Instant.now());
        updated(rome, 2);
        updated(draft, 1);
        question(rome, "APPROVED");
        question(rome, "APPROVED");
        question(rome, "PENDING");

        JsonNode page = topics("");

        assertThat(shown(page)).containsExactly("Brouillon", "Rome");
        JsonNode first = page.path("content").get(0);
        assertThat(first.path("status").asString()).isEqualTo("DRAFT");
        assertThat(first.path("approvedQuestions").asInt()).isZero();
        assertThat(first.path("creatorPseudonym").isNull()).isTrue();
        JsonNode second = page.path("content").get(1);
        assertThat(second.path("topic").path("topicId").asString()).isEqualTo(rome.id().toString());
        assertThat(second.path("closed").asBoolean()).isFalse();
        assertThat(second.path("approvedQuestions").asInt()).isEqualTo(2);
        assertThat(second.path("creatorPseudonym").asString()).startsWith("Ada_");
    }

    @Test
    void aTopicOfJoutioNamesNoCreator() throws Exception {
        PlayerIdentifier joutio = new PlayerIdentifier(AccountIdentifier.SYSTEM.id());
        await().until(() -> players.find(joutio).isPresent());
        topic("Rome", "HISTORY", "PUBLISHED", joutio.id(), 0, Instant.now());

        assertThat(topics("").path("content").get(0).path("creatorPseudonym").isNull()).isTrue();
    }

    @Test
    void eachFilterKeepsItsTopicsAndTheyCombine() throws Exception {
        TopicIdentifier official = topic("Rome");
        jdbc.sql("update topic set official = true where id = ?").param(official.id()).update();
        TopicIdentifier closed = topic("Athènes");
        jdbc.sql("update topic set closed = true where id = ?").param(closed.id()).update();
        topic("Sparte", "HISTORY", "DRAFT", UUID.randomUUID(), 0, Instant.now());

        assertThat(shown(topics("official=true"))).containsExactly("Rome");
        assertThat(shown(topics("official=false"))).containsExactlyInAnyOrder("Athènes", "Sparte");
        assertThat(shown(topics("status=DRAFT"))).containsExactly("Sparte");
        assertThat(shown(topics("closed=true"))).containsExactly("Athènes");
        assertThat(shown(topics("official=true&closed=true"))).isEmpty();
        assertThat(shown(topics(""))).hasSize(3);
    }

    @Test
    void theTopicsToModerateSayHowManyQuestionsAwait() throws Exception {
        TopicIdentifier pending = topic("À valider");
        question(pending, "PENDING");
        question(pending, "PENDING");
        TopicIdentifier reported = topic("Signalé", "SCIENCE", "PUBLISHED", UUID.randomUUID(), 0, Instant.now());
        reportedQuestion(reported, "OPEN", "OPEN");
        TopicIdentifier both = topic("Les deux");
        question(both, "PENDING");
        reportedQuestion(both, "OPEN");
        TopicIdentifier handled = topic("Traité");
        question(handled, "APPROVED");
        question(handled, "REJECTED");
        reportedQuestion(handled, "RESOLVED");

        JsonNode toModerate = topics("todo=true");

        assertThat(shown(toModerate)).containsExactlyInAnyOrder("À valider", "Signalé", "Les deux");
        assertThat(todos(toModerate)).containsOnly(entry("À valider", 2), entry("Signalé", 1), entry("Les deux", 2));
        assertThat(todos(topics(""))).hasSize(4).containsEntry("Traité", 0).containsEntry("Les deux", 2);
        assertThat(shown(topics("todo=true&categories=SCIENCE"))).containsExactly("Signalé");
    }

    @Test
    void severalUniversesCanBeChosen() throws Exception {
        topic("Rome", "HISTORY", "PUBLISHED", UUID.randomUUID(), 0, Instant.now());
        topic("Atomes", "SCIENCE", "DRAFT", UUID.randomUUID(), 0, Instant.now());
        topic("Divers", "GENERAL", "PUBLISHED", UUID.randomUUID(), 0, Instant.now());

        assertThat(shown(topics("categories=HISTORY,SCIENCE"))).containsExactlyInAnyOrder("Rome", "Atomes");
        assertThat(shown(topics("categories=HISTORY,SCIENCE&status=DRAFT"))).containsExactly("Atomes");
    }

    @Test
    void eachSortPutsItsTopicFirst() throws Exception {
        TopicIdentifier created = topic("Dernier créé");
        TopicIdentifier played = topic("Le plus joué", "HISTORY", "PUBLISHED", UUID.randomUUID(), 9, Instant.now());
        TopicIdentifier followed = topic("Le plus suivi");
        TopicIdentifier updated = topic("Dernier modifié");
        for (TopicIdentifier topic : List.of(created, played, followed, updated)) {
            jdbc.sql("update topic set created_at = '2026-01-01T00:00:00Z', updated_at = '2026-01-01T00:00:00Z' where id = ?").param(topic.id()).update();
        }
        jdbc.sql("update topic set created_at = '2026-02-01T00:00:00Z' where id = ?").param(created.id()).update();
        jdbc.sql("update topic set updated_at = '2026-02-01T00:00:00Z' where id = ?").param(updated.id()).update();
        topicFollows.follow(player(), followed);

        assertThat(shown(topics(""))).first().isEqualTo("Dernier modifié");
        assertThat(shown(topics("sort=POPULAR"))).first().isEqualTo("Le plus suivi");
        assertThat(shown(topics("sort=MOST_PLAYED"))).first().isEqualTo("Le plus joué");
        assertThat(shown(topics("sort=RECENT"))).first().isEqualTo("Dernier créé");
    }

    @Test
    void everySearchedWordIsInAName() throws Exception {
        TopicIdentifier rome = topic("Rome antique");
        name(rome, "EN", "Ancient Rome");
        topic("Rome moderne");

        assertThat(shown(topics("q=ANTIQUE rome"))).containsExactly("Rome antique");
        assertThat(shown(topics("q=ancient"))).containsExactly("Rome antique");
        assertThat(shown(topics("q=rome"))).hasSize(2);
        assertThat(shown(topics("q=%"))).hasSize(2);
        assertThat(shown(topics("q=sparte"))).isEmpty();
    }

    @Test
    void thePagesFollowEachOtherWithoutRepeating() throws Exception {
        for (String name : List.of("Un", "Deux", "Trois")) {
            // Modifiés au même instant : l'identifiant départage.
            jdbc.sql("update topic set updated_at = '2026-01-01T00:00:00Z' where id = ?").param(topic(name).id()).update();
        }
        JsonNode first = topics("size=2");
        JsonNode second = topics("size=2&page=1");

        assertThat(first.path("last").asBoolean()).isFalse();
        assertThat(second.path("last").asBoolean()).isTrue();
        assertThat(first.path("totalElements").asInt()).isEqualTo(3);
        assertThat(java.util.stream.Stream.of(first, second).flatMap(it -> shown(it).stream())).containsExactlyInAnyOrder("Un", "Deux", "Trois");
    }

    @Test
    void aDraftWithoutANameIsStillShown() throws Exception {
        TopicIdentifier draft = topic("Sans", "HISTORY", "DRAFT", UUID.randomUUID(), 0, Instant.now());
        jdbc.sql("delete from topic_names where topic_id = ?").param(draft.id()).update();
        jdbc.sql("update topic set category = null where id = ?").param(draft.id()).update();

        assertThat(shown(topics("status=DRAFT"))).containsExactly("Sujet sans nom");
    }

    @Test
    void onlyTheStaffReadsThem() {
        assertThat(read(player(), "")).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/admin/screens/topics")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private void updated(TopicIdentifier topic, int hoursAgo) {
        jdbc.sql("update topic set updated_at = ? where id = ?")
                .params(Instant.now().minus(hoursAgo, ChronoUnit.HOURS).atOffset(ZoneOffset.UTC), topic.id()).update();
    }

    private void question(TopicIdentifier topic, String status) {
        jdbc.sql("insert into question (id, topic, creator, correct, status, answers, correct_answers, open_reports, search_text, translated, created_at, updated_at, updated_by, version) values (?, ?, ?, 'A', ?, 0, 0, 0, 'q', false, now(), now(), ?, 0)")
                .params(UUID.randomUUID(), topic.id(), topic.id(), status, topic.id()).update();
    }

    /** Une question signalée, un signalement par état donné. */
    private void reportedQuestion(TopicIdentifier topic, String... statuses) {
        UUID reported = UUID.randomUUID();
        jdbc.sql("insert into reported_question (id, question, topic, revision, version) values (?, ?, ?, 1, 0)")
                .params(reported, UUID.randomUUID(), topic.id()).update();
        for (String status : statuses) {
            jdbc.sql("insert into question_report (id, reported_question, reporter, game, language, played_text, played_correct_answer, status, reported_at) values (?, ?, ?, ?, 'FR', 'q', 'A', ?, now())")
                    .params(UUID.randomUUID(), reported, UUID.randomUUID(), UUID.randomUUID(), status).update();
        }
    }

    private static Map<String, Integer> todos(JsonNode page) {
        return page.path("content").valueStream()
                .collect(Collectors.toMap(it -> it.path("topic").path("name").asString(), it -> it.path("todo").asInt()));
    }

    private MvcTestResult read(PlayerIdentifier me, String query) {
        return mvc.get().uri("/api/admin/screens/topics?" + query).with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
    }

    private JsonNode topics(String query) throws UnsupportedEncodingException {
        MvcTestResult result = read(staff, query);
        assertThat(result).hasStatusOk();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private static List<String> shown(JsonNode page) {
        return page.path("content").valueStream().map(it -> it.path("topic").path("name").asString()).toList();
    }
}
