package com.joutio.screen.view;

import com.joutio.progression.valueobject.BadgeFamily;
import java.util.List;

/** La collection de badges d'un joueur : tout le catalogue, groupé par famille. */
public record BadgeCollection(int earnedCount, int totalCount, List<Family> families) {

    public record Family(BadgeFamily family, List<BadgeCollectionItem> badges) {}
}
