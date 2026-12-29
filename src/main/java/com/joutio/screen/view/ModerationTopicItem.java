package com.joutio.screen.view;

import com.joutio.topic.valueobject.TopicStatus;
import org.jspecify.annotations.Nullable;

/** Un sujet dans la liste du staff ; {@code creatorPseudonym} est absent sans profil et pour un sujet de Joutio ; {@code todo} : ses questions à valider et signalées. */
public record ModerationTopicItem(TopicItem topic, TopicStatus status, boolean closed, int approvedQuestions, int todo,
                                  @Nullable String creatorPseudonym) {}
