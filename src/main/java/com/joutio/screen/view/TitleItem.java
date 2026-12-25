package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un titre débloqué ; sans sujet quand il n'existe plus. Le client compose le libellé. */
public record TitleItem(@Nullable TopicItem topic, TopicIdentifier topicId, TitleTier tier, Instant unlockedAt) {}
