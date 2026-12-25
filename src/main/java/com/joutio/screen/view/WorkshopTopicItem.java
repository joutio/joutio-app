package com.joutio.screen.view;

import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicStatus;
import org.jspecify.annotations.Nullable;

/** Un sujet de l'atelier dans une liste : ses questions comptées au plafond, et ce qui attend le joueur. */
public record WorkshopTopicItem(TopicItem topic, TopicStatus status, @Nullable TeamRole role, long questions, int todo) {}
