package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.valueobject.TopicCategory;
import java.util.List;

/** L'écran Sujets : chaque univers compté sans le choix d'univers, et la page des sujets. */
public record TopicsScreen(List<Universe> universes, SearchResponse<TopicItem> topics) {

    public record Universe(TopicCategory category, long count) {}
}
