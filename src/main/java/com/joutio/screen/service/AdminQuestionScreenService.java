package com.joutio.screen.service;

import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.jspecify.annotations.Nullable;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.moderation.aggregate.ReportedQuestion;
import com.joutio.moderation.entity.QuestionReport;
import com.joutio.moderation.service.QuestionReportService;
import com.joutio.moderation.valueobject.ReportQueue;
import com.joutio.moderation.valueobject.ReportSort;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.QuestionContent;
import com.joutio.topic.valueobject.QuestionFilter;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.Wording;
import com.joutio.screen.view.AdminQuestionDossier;
import com.joutio.screen.view.AdminQuestionReportItem;
import com.joutio.screen.view.AdminQuestionRow;
import com.joutio.screen.view.EditorQuestion;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.QuestionReportSnapshot;
import com.joutio.screen.view.QuestionReportStats;
import com.joutio.screen.view.StaffQuestionReport;
import com.joutio.screen.view.TeamQuestionReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jmolecules.ddd.types.Association;

/** Les questions dans la console : le catalogue, la file des signalées, le dossier d'une question et les compteurs. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AdminQuestionScreenService {

    private final QuestionService questions;
    private final TopicService topics;
    private final QuestionReportService reports;
    private final DuelPlayerService cards;

    /** Le catalogue ; {@code reportedOnly} ne garde que les questions déjà signalées. */
    public SearchResponse<AdminQuestionRow> catalogue(QuestionFilter filter, boolean reportedOnly, Pageable page) {
        Page<Question> found = reportedOnly ? questions.catalogue(filter, reports.reported(), page) : questions.catalogue(filter, page);
        Map<QuestionIdentifier, ReportedQuestion> reported = reports.byQuestion(found.map(Question::getId).getContent());
        Map<TopicIdentifier, String> names = topicNames();
        return SearchResponse.of(found, question -> row(question, reported.get(question.getId()), names));
    }

    /** La file des questions signalées qui existent encore. */
    public SearchResponse<AdminQuestionRow> queue(ReportQueue queue, ReportSort sort, @Nullable TopicIdentifier topic,
                                                  boolean suspendedOnly, int page, int size) {
        Set<QuestionIdentifier> existing = questions.byId(reports.reported()).values().stream()
                .filter(it -> !suspendedOnly || it.getStatus() == QuestionStatus.SUSPENDED)
                .map(Question::getId)
                .collect(Collectors.toSet());
        Page<ReportedQuestion> found = reports.queue(queue, sort, topic, existing, PageRequest.of(page, size));
        Map<QuestionIdentifier, Question> sheets = questions.byId(found.map(it -> it.getQuestion().getId()).getContent());
        Map<TopicIdentifier, String> names = topicNames();
        return SearchResponse.of(found, reported -> row(sheets.get(reported.getQuestion().getId()), reported, names));
    }

    public AdminQuestionDossier dossier(QuestionIdentifier id) {
        Question question = questions.find(id).orElseThrow(Question::notFound);
        ReportedQuestion reported = reports.find(id).orElse(null);
        List<QuestionReport> all = reported == null ? List.of() : reported.newestFirst();
        Map<PlayerIdentifier, PlayerCard> reporters = cards.cards(all.stream().map(it -> it.getReporter().getId()).distinct().toList())
                .entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, it -> it.getValue().player()));
        return new AdminQuestionDossier(row(question, reported, topicNames()), all.stream()
                .map(report -> new AdminQuestionReportItem(staff(report), reporters.get(report.getReporter().getId())))
                .toList());
    }

    public QuestionReportStats stats() {
        return new QuestionReportStats(reports.openReports(), reports.openQuestions(), questions.count(QuestionStatus.SUSPENDED),
                questions.count(QuestionStatus.ARCHIVED));
    }

    private Map<TopicIdentifier, String> topicNames() {
        return topics.all().stream().collect(Collectors.toMap(Topic::getId, topic -> topic.name(Language.FR)));
    }

    private static AdminQuestionRow row(Question question, @Nullable ReportedQuestion reported, Map<TopicIdentifier, String> names) {
        EditorQuestion editor = reported == null
                ? EditorQuestion.of(question, 0, 0, null)
                : EditorQuestion.of(question, reported.open(), reported.getReports().size(), reported.lastReportedAt().orElse(null));
        return new AdminQuestionRow(editor, names.get(question.getTopic().getId()));
    }

    private static StaffQuestionReport staff(QuestionReport report) {
        Wording played = new Wording(report.getPlayedText(), report.getPlayedAnswers().get(com.joutio.topic.valueobject.Choice.A),
                report.getPlayedAnswers().get(com.joutio.topic.valueobject.Choice.B), report.getPlayedAnswers().get(com.joutio.topic.valueobject.Choice.C),
                report.getPlayedAnswers().get(com.joutio.topic.valueobject.Choice.D), null);
        QuestionReportSnapshot snapshot = new QuestionReportSnapshot(QuestionContent.of(Map.of(report.getLanguage(), played)),
                report.getPlayedCorrectAnswer(), report.getPlayedImageUrl());
        TeamQuestionReport team = new TeamQuestionReport(report.getId(), report.getReasons(), report.getComment(), report.getLanguage(),
                snapshot, report.getStatus(), report.getReportedAt(), report.getReviewedAt(), report.getNote());
        return new StaffQuestionReport(report.getReporter().getId(),
                report.getReviewedBy() == null ? null : report.getReviewedBy().getId(), team);
    }
}
