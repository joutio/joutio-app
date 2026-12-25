package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import java.util.List;

/** Mes sujets. */
public record WorkshopScreen(CreationQuotaItem quota, List<WorkshopTopicItem> todo, SearchResponse<WorkshopTopicItem> topics) {}
