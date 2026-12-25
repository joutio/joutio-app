package com.joutio.screen.view;

import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeFamily;
import com.joutio.progression.valueobject.BadgeTier;

/** Un badge en bref : son libellé source, sa famille et son palier, que le client n'a pas à connaître. */
public record BadgeItem(Badge code, String label, BadgeFamily family, BadgeTier tier) {

    public static BadgeItem of(Badge badge) {
        return new BadgeItem(badge, badge.label(), badge.family(), badge.tier());
    }
}
