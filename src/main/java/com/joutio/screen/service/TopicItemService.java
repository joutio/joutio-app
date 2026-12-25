package com.joutio.screen.service;

import com.joutio.progression.valueobject.UnlockedTitle;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.screen.view.EquippedTitleItem;
import com.joutio.screen.view.TitleItem;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

/** Les sujets et les titres que plusieurs écrans montrent, les sujets lus en une fois. Un sujet disparu n'a pas de nom. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TopicItemService {

    private final TopicService topics;

    public Map<TopicIdentifier, TopicItem> byId(Collection<TopicIdentifier> ids, Language language) {
        return topics.byId(ids).values().stream()
                .map(topic -> TopicItem.of(topic, language))
                .collect(Collectors.toMap(TopicItem::topicId, item -> item));
    }

    /** Les sujets de ces titres, et celui du titre porté. */
    public Map<TopicIdentifier, TopicItem> of(List<UnlockedTitle> titles, @Nullable WornTitle worn, Language language) {
        return byId(Stream.concat(
                titles.stream().map(title -> title.topic().getId()),
                Stream.ofNullable(worn).map(WornTitle::topic)).distinct().toList(), language);
    }

    public static TitleItem title(UnlockedTitle title, Map<TopicIdentifier, TopicItem> named) {
        TopicIdentifier topic = title.topic().getId();
        return new TitleItem(named.get(topic), topic, title.tier(), title.unlockedAt());
    }

    public static @Nullable EquippedTitleItem equipped(@Nullable WornTitle worn, Map<TopicIdentifier, TopicItem> named) {
        return worn == null ? null : new EquippedTitleItem(named.get(worn.topic()), worn.topic(), worn.tier());
    }
}
