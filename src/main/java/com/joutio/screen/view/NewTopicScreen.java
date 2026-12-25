package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Nouveau sujet : le sujet publié qui porte déjà ce nom. */
public record NewTopicScreen(@Nullable TopicItem sameName) {}
