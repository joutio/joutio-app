package com.joutio.topic.service;

import static com.joutio.topic.TopicFixtures.question;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.QuestionFilter;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicStatus;
import com.joutio.topic.valueobject.Wording;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.TopicFixtures;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.valueobject.Difficulty;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
class QuestionServiceTests {

    @Autowired QuestionService service;
    @Autowired Topics topics;
    @Autowired Questions questions;

    @Autowired AccountService accounts;
    @Autowired TopicTeamService team;
    @Autowired TopicService topicService;

    Topic topic;
    PlayerIdentifier ada;
    PlayerIdentifier bob;

    @BeforeEach
    void publishedTopic() {
        topic = topics.save(TopicFixtures.published());
        ada = register();
        bob = register();
        accounts.grantPremium(new AccountIdentifier(ada.id()), PremiumSource.MANUAL, null, Account.SYSTEM);
    }

    PlayerIdentifier register() {
        PlayerIdentifier player = new PlayerIdentifier(UUID.randomUUID());
        accounts.register(new AccountIdentifier(player.id()), new Email(player.id() + "@joutio.test"), null);
        return player;
    }

    /** Un sujet d'ada, publié avec ce nombre de questions approuvées. */
    TopicIdentifier published(int approved) {
        TopicIdentifier id = topicService.create(ada, Map.of(Language.FR, new TopicName("Sujet")), null, TopicCategory.GENERAL, null);
        for (int i = 0; i < approved; i++) {
            service.approve(propose(id, ada, "Question " + i), ada);
        }
        topicService.publish(id, ada);
        return id;
    }

    QuestionIdentifier propose(TopicIdentifier id, PlayerIdentifier author, String text) {
        return service.create(id, author, Map.of(Language.FR, new Wording(text, "a", "b", "c", "d", null)), Choice.A, null);
    }

    List<QuestionIdentifier> questionsOf(TopicIdentifier id) {
        return service.catalogue(new QuestionFilter(id, null, null, null, null, null, null), PageRequest.of(0, 50, Sort.by("createdAt")))
                .map(Question::getId).toList();
    }

    Topic reload(TopicIdentifier id) {
        return topics.findById(id).orElseThrow();
    }

    @Test
    void twoQuestionsCannotExceedThePlan() throws Exception {
        accounts.revokePremium(new AccountIdentifier(ada.id()), null, Account.SYSTEM);
        TopicIdentifier id = topicService.create(ada, Map.of(Language.FR, new TopicName("Sujet")), null, TopicCategory.GENERAL, null);
        for (int i = 0; i < 29; i++) {
            propose(id, ada, "Question " + i);
        }
        assertThat(refusalsOfTwo(() -> propose(id, ada, "Une"), () -> propose(id, ada, "Deux"))).containsExactly("urn:joutio:question:quotaExceeded");
        assertThat(service.counted(id)).isEqualTo(30);
    }

    /** Les deux demandes partent ensemble ; rend le type de chaque refus. */
    static List<String> refusalsOfTwo(Runnable first, Runnable second) throws Exception {
        List<String> refusals = new ArrayList<>();
        CyclicBarrier start = new CyclicBarrier(2);
        try (var devices = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Callable<Void>> requests = Stream.of(first, second).<Callable<Void>>map(request -> () -> {
                start.await();
                request.run();
                return null;
            }).toList();
            for (Future<Void> device : devices.invokeAll(requests)) {
                try {
                    device.get();
                } catch (ExecutionException refusal) {
                    refusals.add(((Problem) refusal.getCause()).getBody().getType().toString());
                }
            }
        }
        return refusals;
    }

    @Test
    void suspendingTheSeventhQuestionUnpublishesTheTopic() {
        TopicIdentifier id = published(7);
        PlayerIdentifier staff = register();
        accounts.grantStaff(new AccountIdentifier(staff.id()));
        Instant fresh = reload(id).getFreshAt();
        service.suspend(questionsOf(id).getFirst(), staff, "note");
        assertThat(reload(id).getStatus()).isEqualTo(TopicStatus.DRAFT);
        assertThat(reload(id).getFreshAt()).isAfterOrEqualTo(fresh);
    }

    @Test
    void archivingOrDeletingTheSeventhQuestionUnpublishesTheTopic() {
        TopicIdentifier archived = published(7);
        service.archive(questionsOf(archived).getFirst(), ada, null);
        assertThat(reload(archived).getStatus()).isEqualTo(TopicStatus.DRAFT);
        topicService.unpublish(archived, ada);
        TopicIdentifier deleted = published(7);
        service.delete(questionsOf(deleted).getFirst(), ada);
        assertThat(reload(deleted).getStatus()).isEqualTo(TopicStatus.DRAFT);
    }

    @Test
    void rejectingTheSeventhQuestionKeepsTheTopicPublished() {
        TopicIdentifier id = published(7);
        service.reject(questionsOf(id).getFirst(), ada, "motif");
        assertThat(reload(id).getStatus()).isEqualTo(TopicStatus.PUBLISHED);
    }

    @Test
    void theTopicIsFreshWhenItsApprovedQuestionsChange() throws Exception {
        TopicIdentifier id = published(8);
        QuestionIdentifier pending = propose(id, ada, "En attente");
        Instant before = reload(id).getFreshAt();
        Thread.sleep(5);
        service.archive(pending, ada, null);
        assertThat(reload(id).getFreshAt()).isEqualTo(before);
        service.reject(questionsOf(id).getFirst(), ada, "motif");
        assertThat(reload(id).getFreshAt()).isAfter(before);
    }

    @RepeatedTest(3)
    void twoRemovalsTogetherUnpublishTheTopic() throws Exception {
        TopicIdentifier id = published(8);
        List<QuestionIdentifier> asked = questionsOf(id);
        assertThat(refusalsOfTwo(() -> service.archive(asked.get(0), ada, null), () -> service.delete(asked.get(1), ada))).isEmpty();
        assertThat(reload(id).getStatus()).isEqualTo(TopicStatus.DRAFT);
    }

    @Test
    void aDeletedAuthorTakesTheirQuestions() {
        TopicIdentifier other = published(7);
        TopicIdentifier id = topicService.create(ada, Map.of(Language.FR, new TopicName("À six")), null, TopicCategory.GENERAL, null);
        for (int i = 0; i < 6; i++) {
            service.approve(propose(id, ada, "Question " + i), ada);
        }
        team.add(id, ada, bob, TeamRole.WRITER);
        QuestionIdentifier seventh = propose(id, bob, "La septième");
        service.approve(seventh, ada);
        topicService.publish(id, ada);

        accounts.delete(new AccountIdentifier(bob.id()));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(reload(id).getStatus()).isEqualTo(TopicStatus.DRAFT));
        assertThat(questions.findById(seventh)).isEmpty();
        assertThat(questionsOf(id)).hasSize(6);
        assertThat(reload(other).getStatus()).isEqualTo(TopicStatus.PUBLISHED);
    }

    @Test
    void theListIsFilteredAndSorted() {
        TopicIdentifier id = topicService.create(ada, Map.of(Language.FR, new TopicName("Sujet")), null, TopicCategory.GENERAL, null);
        team.add(id, ada, bob, TeamRole.WRITER);
        QuestionIdentifier zebre = propose(id, ada, "Le zèbre d'Afrique ?");
        QuestionIdentifier abeille = propose(id, bob, "L'abeille à 100% ?");
        QuestionIdentifier gone = propose(id, ada, "Partie");
        service.approve(zebre, ada);
        service.reword(zebre, ada, Language.EN, new Wording("The zebra of Africa?", "a", "b", "c", "d", null));
        service.archive(gone, ada, null);
        QuestionFilter all = new QuestionFilter(id, null, null, null, null, null, null);

        assertThat(list(ada, all, "createdAt", Sort.Direction.DESC)).containsExactly(gone, abeille, zebre);
        assertThat(list(ada, all, "createdAt", Sort.Direction.ASC)).containsExactly(zebre, abeille, gone);
        assertThat(list(ada, all, "textFr", Sort.Direction.ASC)).containsExactly(abeille, zebre, gone);
        assertThat(list(ada, all, "openReports", Sort.Direction.DESC)).containsExactlyInAnyOrder(abeille, gone, zebre);
        assertThat(list(bob, all, "createdAt", Sort.Direction.DESC)).containsExactly(abeille);
        assertThat(list(ada, new QuestionFilter(id, null, "AFRIQUE zebre", null, null, null, null), "createdAt", Sort.Direction.DESC))
                .containsExactly(zebre);
        assertThat(list(ada, new QuestionFilter(id, null, "100%", null, null, null, null), "createdAt", Sort.Direction.DESC)).containsExactly(abeille);
        assertThat(list(ada, new QuestionFilter(id, null, "1_0", null, null, null, null), "createdAt", Sort.Direction.DESC)).containsExactly(abeille);
        assertThat(list(ada, new QuestionFilter(id, null, null, QuestionStatus.ARCHIVED, null, null, null), "createdAt", Sort.Direction.DESC))
                .containsExactly(gone);
        assertThat(list(ada, new QuestionFilter(id, null, null, null, true, null, null), "createdAt", Sort.Direction.DESC)).containsExactly(zebre);
        assertThat(list(ada, new QuestionFilter(id, null, null, null, false, null, null), "createdAt", Sort.Direction.DESC)).containsExactly(gone, abeille);
        assertThat(list(ada, new QuestionFilter(id, null, null, null, null, true, null), "createdAt", Sort.Direction.DESC)).isEmpty();
        assertThat(list(ada, new QuestionFilter(id, null, null, null, null, null, Difficulty.EASY), "createdAt", Sort.Direction.DESC)).isEmpty();
        assertThat(questionsOf(id)).containsExactly(zebre, abeille, gone);
    }

    List<QuestionIdentifier> list(PlayerIdentifier me, QuestionFilter filter, String property, Sort.Direction direction) {
        return service.workshop(me, filter, PageRequest.of(0, 20, Sort.by(direction, property))).map(Question::getId).toList();
    }

    QuestionIdentifier add(Difficulty difficulty, Language... languages) {
        return questions.save(question(topic, difficulty, languages)).getId();
    }

    List<QuestionIdentifier> draw(Set<QuestionIdentifier> played, Language... languages) {
        return service.draw(topic.getId(), List.of(languages), Difficulty.EASY, played).stream().map(Question::getId).toList();
    }

    @Test
    void theDrawPrefersUnplayedThenTheTargetDifficultyThenUnknown() {
        QuestionIdentifier played = add(Difficulty.EASY, Language.FR);
        QuestionIdentifier other = add(Difficulty.HARD, Language.FR);
        QuestionIdentifier unknown = add(null, Language.FR);
        QuestionIdentifier target = add(Difficulty.EASY, Language.FR);
        assertThat(draw(Set.of(played), Language.FR)).containsExactly(target, unknown, other, played);
    }

    @Test
    void theDrawOnlyTakesQuestionsWrittenInEveryLanguage() {
        add(Difficulty.EASY, Language.FR);
        QuestionIdentifier both = add(Difficulty.EASY, Language.FR, Language.EN);
        assertThat(draw(Set.of(), Language.FR, Language.EN)).containsExactly(both);
    }

    @Test
    void anUnpublishedTopicCannotBePlayed() {
        Topic draft = topics.save(TopicFixtures.topic());
        for (TopicIdentifier id : List.of(draft.getId(), new TopicIdentifier(UUID.randomUUID()))) {
            assertThatThrownBy(() -> service.draw(id, List.of(Language.FR), Difficulty.EASY, Set.of()))
                    .isInstanceOfSatisfying(Problem.class, it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:topic:unavailable"));
        }
    }

    @Test
    void fewerThanSevenQuestionsAreReturnedAsTheyAre() {
        IntStream.range(0, 3).forEach(i -> add(Difficulty.EASY, Language.FR));
        assertThat(draw(Set.of(), Language.FR)).hasSize(3);
        IntStream.range(0, 6).forEach(i -> add(Difficulty.EASY, Language.FR));
        assertThat(draw(Set.of(), Language.FR)).hasSize(7);
    }
}
