package com.joutio.screen.web;

import com.joutio.moderation.valueobject.ReportSort;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ModerationQuestionsScreenService;
import com.joutio.screen.view.StaffQuestionItem;
import com.joutio.screen.view.StaffQuestionScreen;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.QuestionIdentifier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Modération › Questions, dans les apps, relu au signal {@code MODERATION}. */
@RestController
@RequestMapping("/api/admin/screens/questions")
@RequiredArgsConstructor
class ModerationQuestionsScreenController {

    private final ModerationQuestionsScreenService screens;

    @GetMapping
    SearchResponse<StaffQuestionItem> staffQuestions(@RequestAttribute PlayerIdentifier me,
                                                     @RequestParam(defaultValue = "false") boolean closed,
                                                     @RequestParam(defaultValue = "RECENT_REPORT") ReportSort sort,
                                                     @RequestParam(defaultValue = "0") @Min(0) int page,
                                                     @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.questions(me, closed, sort, PageRequest.of(page, size));
    }

    @GetMapping("/{questionId}")
    StaffQuestionScreen staffQuestion(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId) {
        return screens.question(me, questionId);
    }
}
