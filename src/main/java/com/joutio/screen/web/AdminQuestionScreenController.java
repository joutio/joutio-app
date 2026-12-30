package com.joutio.screen.web;

import org.jspecify.annotations.Nullable;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.moderation.valueobject.ReportQueue;
import com.joutio.moderation.valueobject.ReportSort;
import com.joutio.screen.service.AdminQuestionScreenService;
import com.joutio.screen.view.AdminQuestionDossier;
import com.joutio.screen.view.AdminQuestionRow;
import com.joutio.screen.view.QuestionReportStats;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.QuestionFilter;
import com.joutio.topic.valueobject.QuestionStatus;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** Les questions dans la console. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
class AdminQuestionScreenController {

    private final AdminQuestionScreenService screens;

    @GetMapping("/questions")
    SearchResponse<AdminQuestionRow> questions(@RequestParam(required = false) @Size(max = 100) String q,
                                               @RequestParam(required = false) TopicIdentifier topicId,
                                               @RequestParam(required = false) QuestionStatus status,
                                               @RequestParam(required = false) Difficulty difficulty,
                                               @RequestParam(required = false) Boolean reportedOnly,
                                               @RequestParam(required = false) QuestionSort sort,
                                               @RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        QuestionFilter filter = new QuestionFilter(topicId, null, q, status, null, null, difficulty, null);
        Sort order = Sort.by(Sort.Direction.DESC, sort == QuestionSort.RECENT_CREATED ? "createdAt" : "updatedAt");
        return screens.catalogue(filter, Boolean.TRUE.equals(reportedOnly), PageRequest.of(page, size, order));
    }

    @GetMapping("/questions/{questionId}")
    AdminQuestionDossier dossier(@PathVariable QuestionIdentifier questionId) {
        return screens.dossier(questionId);
    }

    @GetMapping("/question-reports")
    SearchResponse<AdminQuestionRow> reports(@RequestParam(required = false) ReportQueue queue,
                                             @RequestParam(required = false) TopicIdentifier topicId,
                                             @RequestParam(required = false) Boolean suspendedOnly,
                                             @RequestParam(required = false) ReportSort sort,
                                             @RequestParam(defaultValue = "0") @Min(0) int page,
                                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return screens.queue(queue == null ? ReportQueue.OPEN : queue, sort == null ? ReportSort.RECENT_REPORT : sort, topicId,
                Boolean.TRUE.equals(suspendedOnly), page, size);
    }

    @GetMapping("/question-reports/stats")
    QuestionReportStats stats() {
        return screens.stats();
    }

    enum QuestionSort {RECENT_UPDATED, RECENT_CREATED}
}
