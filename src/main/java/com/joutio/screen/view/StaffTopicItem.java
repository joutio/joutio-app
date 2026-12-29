package com.joutio.screen.view;

import com.joutio.topic.valueobject.TopicStatus;

/** Un sujet dans l'onglet Sujets du staff ; {@code todo} : ses questions à valider et signalées. */
public record StaffTopicItem(TopicItem topic, TopicStatus status, boolean closed, int todo) {}
