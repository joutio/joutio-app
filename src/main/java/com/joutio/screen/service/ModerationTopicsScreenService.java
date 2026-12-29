package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.ModerationTopicItem;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.StaffTopicFilter;
import com.joutio.topic.valueobject.StaffTopicOrder;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

/** Modération › Sujets : tous les sujets, brouillons compris, pour le staff. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ModerationTopicsScreenService {

    private static final PlayerIdentifier JOUTIO = new PlayerIdentifier(AccountIdentifier.SYSTEM.id());

    private final TopicService topics;
    private final QuestionService questions;
    private final PlayerService players;

    public SearchResponse<ModerationTopicItem> topics(PlayerIdentifier me, StaffTopicFilter filter, StaffTopicOrder order, Pageable page) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        Page<Topic> found = topics.moderated(filter, order, page);
        Map<TopicIdentifier, Long> approved = questions.approvedCounts(found.map(Topic::getId).getContent());
        Map<PlayerIdentifier, Player> creators = players.byId(found.stream().map(topic -> topic.getCreator().getId())
                .filter(creator -> !creator.equals(JOUTIO)).distinct().toList());
        return SearchResponse.of(found, topic -> {
            Player creator = creators.get(topic.getCreator().getId());
            return new ModerationTopicItem(TopicItem.of(topic, language), topic.getStatus(), topic.isClosed(),
                    approved.getOrDefault(topic.getId(), 0L).intValue(), creator == null ? null : creator.getPseudonym().pseudonym());
        });
    }
}
