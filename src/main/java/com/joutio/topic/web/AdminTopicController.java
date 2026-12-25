package com.joutio.topic.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.ClosureReason;
import com.joutio.topic.valueobject.TopicStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Les sujets dans la console : la liste, le badge « Officiel », la fermeture et la réouverture. */
@RestController
@RequestMapping("/api/admin/topics")
@RequiredArgsConstructor
class AdminTopicController {

    private final TopicService topics;
    private final QuestionService questions;

    @GetMapping
    List<StaffTopicOption> topics() {
        return topics.all().stream().map(this::option).toList();
    }

    @PutMapping("/{topicId}/official")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void official(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.markOfficial(topicId, me, true);
    }

    @DeleteMapping("/{topicId}/official")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unofficial(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.markOfficial(topicId, me, false);
    }

    @PutMapping("/{topicId}/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @Valid @RequestBody CloseTopicRequest request) {
        topics.close(topicId, me, new ClosureReason(request.reason()));
    }

    @DeleteMapping("/{topicId}/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reopen(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.reopen(topicId, me);
    }

    private StaffTopicOption option(Topic topic) {
        Map<Language, String> names = new EnumMap<>(Language.class);
        topic.getNames().forEach((language, name) -> names.put(language, name.name()));
        return new StaffTopicOption(topic.getId(), names, topic.getStatus(), (int) questions.approvedCount(topic.getId()),
                topic.isOfficial(), topic.isClosed());
    }

    record CloseTopicRequest(@NotBlank @Size(max = 500) String reason) {}

    record StaffTopicOption(TopicIdentifier topicId, Map<Language, String> names, TopicStatus status, int approvedQuestions, boolean official,
                            boolean closed) {}
}
