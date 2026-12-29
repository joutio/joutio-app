package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ModerationTopicsScreenService;
import com.joutio.screen.view.ModerationTopicItem;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.valueobject.StaffTopicFilter;
import com.joutio.topic.valueobject.StaffTopicOrder;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Modération › Sujets, dans les apps, relu au signal {@code MODERATION}. */
@RestController
@RequiredArgsConstructor
class ModerationTopicsScreenController {

    private final ModerationTopicsScreenService screens;

    @GetMapping("/api/admin/screens/topics")
    SearchResponse<ModerationTopicItem> topics(@RequestAttribute PlayerIdentifier me,
                                               @RequestParam(defaultValue = "") @Size(max = 100) String q,
                                               @RequestParam(defaultValue = "") List<TopicCategory> categories,
                                               @RequestParam(required = false) Boolean official,
                                               @RequestParam(required = false) TopicStatus status,
                                               @RequestParam(required = false) Boolean closed,
                                               @RequestParam(defaultValue = "false") boolean todo,
                                               @RequestParam(defaultValue = "UPDATED") StaffTopicOrder sort,
                                               @RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.topics(me, new StaffTopicFilter(q, Set.copyOf(categories), official, status, closed, null), todo, sort, PageRequest.of(page, size));
    }
}
