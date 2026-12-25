package com.joutio.screen.view;

import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeTier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un badge et la progression d'un joueur vers lui, plafonnée à la cible. */
public record BadgeCollectionItem(Badge code, String label, BadgeTier tier, BadgeMetric metric, int target, boolean earned, int progress,
                                  @Nullable Instant earnedAt) {}
