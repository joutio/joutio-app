package com.joutio.topic.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.spi.ImageUsage;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.List;
import org.jmolecules.ddd.types.Association;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.Topics;
import java.util.Collection;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Les bannières et pictogrammes des sujets, et les images des questions. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
class TopicImageUsageService implements ImageUsage {

    private final Topics topics;
    private final Questions questions;

    /** Les sujets de ce compte partent avec toutes leurs questions, et ses questions chez les autres partent aussi. */
    @Override
    public Collection<String> shownWithout(Collection<String> urls, AccountIdentifier leaving) {
        Association<Player, PlayerIdentifier> creator = Association.forId(new PlayerIdentifier(leaving.id()));
        List<Association<Topic, TopicIdentifier>> theirs = topics.findByMembersPlayer(creator).stream()
                .filter(topic -> topic.getCreator().equals(creator))
                .<Association<Topic, TopicIdentifier>>map(topic -> Association.forId(topic.getId()))
                .toList();
        return Stream.of(topics.bannersAmong(urls, creator), topics.pictogramsAmong(urls, creator), questions.imagesAmong(urls, creator, theirs))
                .flatMap(Collection::stream)
                .toList();
    }

    @Override
    public Collection<String> used(Collection<String> urls) {
        return Stream.of(topics.bannersAmong(urls), topics.pictogramsAmong(urls), questions.imagesAmong(urls))
                .flatMap(Collection::stream)
                .toList();
    }
}
