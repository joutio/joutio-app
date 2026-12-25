package com.joutio.topic.valueobject;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Les plafonds de création du créateur d'un sujet : sujets publiés, questions par sujet. */
@Getter
@RequiredArgsConstructor
public enum TopicPlan {
    FREE(1, 30), PREMIUM(10, 150);

    private final int maxPublishedTopics;
    private final int maxQuestionsPerTopic;

    public static TopicPlan of(boolean premium) {
        return premium ? PREMIUM : FREE;
    }
}
