package com.joutio.topic.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicDescription;
import com.joutio.topic.valueobject.TopicName;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.EnumMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/topics")
@RequiredArgsConstructor
class TopicController {

    private final TopicService topics;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<TopicCreated> create(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody CreateTopicRequest request) {
        Map<Language, TopicName> names = new EnumMap<>(Language.class);
        request.names().forEach((language, name) -> names.put(language, new TopicName(name)));
        String description = request.description();
        TopicDescription french = description == null || description.isBlank() ? null : new TopicDescription(description);
        TopicIdentifier topic = topics.create(me, names, french, request.category(), request.bannerUrl());
        return ResponseEntity.created(URI.create("/api/screens/workshop/" + topic.id())).body(new TopicCreated(topic));
    }

    @PutMapping("/{topicId}/names/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void name(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable Language language,
              @Valid @RequestBody UpdateTopicNameRequest request) {
        topics.rename(topicId, me, language, new TopicName(request.name()));
    }

    @PutMapping("/{topicId}/descriptions/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void description(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable Language language,
                     @Valid @RequestBody UpdateTopicDescriptionRequest request) {
        topics.describe(topicId, me, language, new TopicDescription(request.description()));
    }

    @DeleteMapping("/{topicId}/descriptions/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearDescription(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable Language language) {
        topics.describe(topicId, me, language, null);
    }

    @PutMapping("/{topicId}/titles/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void titles(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable Language language,
                @Valid @RequestBody UpdateTopicTitlesRequest request) {
        topics.retitle(topicId, me, language, request.titles());
    }

    @PutMapping("/{topicId}/category")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void category(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                  @Valid @RequestBody UpdateTopicCategoryRequest request) {
        topics.categorize(topicId, me, request.category());
    }

    @PutMapping("/{topicId}/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void banner(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                @Valid @RequestBody UpdateTopicBannerRequest request) {
        topics.changeBanner(topicId, me, request.url());
    }

    @DeleteMapping("/{topicId}/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearBanner(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.changeBanner(topicId, me, null);
    }

    @PutMapping("/{topicId}/pictogram")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void pictogram(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                   @Valid @RequestBody UpdateTopicPictogramRequest request) {
        topics.changePictogram(topicId, me, request.url());
    }

    @DeleteMapping("/{topicId}/pictogram")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearPictogram(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.changePictogram(topicId, me, null);
    }

    @PutMapping("/{topicId}/publication")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void publish(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.publish(topicId, me);
    }

    @DeleteMapping("/{topicId}/publication")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unpublish(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.unpublish(topicId, me);
    }

    @DeleteMapping("/{topicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.delete(topicId, me);
    }

    record CreateTopicRequest(@NotEmpty Map<Language, String> names, @Nullable @Size(max = 500) String description,
                              @NotNull TopicCategory category, @Nullable @Size(max = 1024) String bannerUrl) {}

    record TopicCreated(TopicIdentifier topicId) {}

    record UpdateTopicNameRequest(@NotBlank @Size(max = 255) String name) {}

    record UpdateTopicDescriptionRequest(@NotBlank @Size(max = 500) String description) {}

    record UpdateTopicTitlesRequest(@NotNull Map<TitleTier, String> titles) {}

    record UpdateTopicCategoryRequest(@NotNull TopicCategory category) {}

    record UpdateTopicBannerRequest(@NotBlank @Size(max = 1024) String url) {}

    record UpdateTopicPictogramRequest(@NotBlank @Size(max = 1024) String url) {}
}
