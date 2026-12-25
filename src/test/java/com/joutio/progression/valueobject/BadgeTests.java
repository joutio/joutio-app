package com.joutio.progression.valueobject;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.topic.valueobject.TitleTier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class BadgeTests {

    static final Map<BadgeFamily, List<Badge>> LADDERS = Arrays.stream(Badge.values()).filter(it -> !it.isOneShot()).collect(Collectors.groupingBy(Badge::family));

    @Test
    void theCatalogueHasEightyEightBadges() {
        assertThat(Badge.values()).hasSize(88);
        assertThat(Badge.values()).allMatch(it -> it.target() > 0);
    }

    @Test
    void everyLadderHasSevenIncreasingTiers() {
        assertThat(LADDERS).hasSize(12).allSatisfy((family, ladder) -> {
            assertThat(ladder).extracting(Badge::tier).containsExactly(BadgeTier.values());
            assertThat(ladder).extracting(Badge::metric).containsOnly(ladder.getFirst().metric());
            assertThat(ladder).extracting(Badge::target).isSorted().doesNotHaveDuplicates();
        });
    }

    @Test
    void theOneShotBadgesAreTheFourExploits() {
        assertThat(Arrays.stream(Badge.values()).filter(Badge::isOneShot))
                .containsExactly(Badge.FIRST_WIN, Badge.LIGHTNING, Badge.PERFECT, Badge.STREAK_MASTER)
                .allMatch(it -> it.family() == BadgeFamily.EXPLOIT);
    }

    @Test
    void theMasteryBadgesFollowTheTitleThresholds() {
        assertThat(LADDERS.get(BadgeFamily.MASTERY)).extracting(Badge::target).containsExactly(1, 500, 1_500, 4_000, 9_000, 21_000, 45_000);
        assertThat(LADDERS.get(BadgeFamily.MASTERY).stream().skip(1)).extracting(Badge::target)
                .containsExactlyElementsOf(Arrays.stream(TitleTier.values()).skip(1).map(TitleTier::getXp).toList());
    }

    @Test
    void everyCollectionBadgeIsReachable() {
        assertThat(LADDERS.get(BadgeFamily.COLLECTION)).allMatch(it -> it.target() < Badge.values().length);
    }
}
