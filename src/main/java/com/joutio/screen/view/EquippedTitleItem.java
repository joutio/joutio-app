package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import org.jspecify.annotations.Nullable;

/** Le titre porté par un joueur : un palier dans un sujet, absent quand le sujet n'existe plus. */
public record EquippedTitleItem(@Nullable TopicItem topic, TopicIdentifier topicId, TitleTier tier) {}
