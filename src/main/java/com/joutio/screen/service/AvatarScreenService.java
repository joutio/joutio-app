package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.aggregate.PlayerProgress;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.progression.valueobject.Badge;
import com.joutio.screen.view.AvatarScreen;
import com.joutio.screen.view.BadgeCollectionItem;
import com.joutio.screen.view.EquippedTitle;
import com.joutio.screen.view.LockerStylesStyleAccess;
import com.joutio.screen.view.MicahRewardItem;
import com.joutio.screen.view.PlayerAvatar;
import com.joutio.screen.view.PlayerLocker;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** L'éditeur d'avatar, relu à l'ouverture et aux signaux {@code LOCKER} et {@code PROGRESSION}. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AvatarScreenService {

    private final LockerService lockers;
    private final PlayerProgressService progress;
    private final AccountService accounts;

    public AvatarScreen of(PlayerIdentifier me) {
        Optional<Locker> locker = lockers.find(me);
        PlayerProgress played = progress.of(me);
        boolean premium = accounts.premium(new AccountIdentifier(me.id()));
        boolean unlocked = played.micahUnlocked();
        Optional<Avatar> avatar = locker.flatMap(Locker::avatar);
        PlayerLocker shown = new PlayerLocker(me,
                avatar.map(PlayerAvatar::of).orElse(null),
                locker.flatMap(Locker::title).map(title -> new EquippedTitle(title.topic(), title.tier().name())).orElse(null),
                unlocked ? Set.of(PlayerAvatar.Style.MICAH) : Set.of(),
                premium,
                Arrays.stream(AvatarStyle.values())
                        .map(style -> new LockerStylesStyleAccess(PlayerAvatar.Style.valueOf(style.name()), style.state(premium, unlocked)))
                        .toList(),
                locker.map(Locker::getVersion).orElse(-1L));
        return new AvatarScreen(shown, micah(me));
    }

    /** La récompense Micah, aussi montrée par la Série. */
    public MicahRewardItem micah(PlayerIdentifier me) {
        PlayerProgress played = progress.of(me);
        boolean worn = lockers.find(me).flatMap(Locker::avatar).map(it -> it.style() == AvatarStyle.MICAH).orElse(false);
        return new MicahRewardItem(assiduity(me, played), played.micahUnlocked(), worn);
    }

    /** La progression affichée est la série en cours, même une fois le badge gagné. */
    private BadgeCollectionItem assiduity(PlayerIdentifier me, PlayerProgress played) {
        Badge badge = Badge.ASSIDUITY_BRONZE;
        Instant earnedAt = played.getBadges().get(badge);
        return new BadgeCollectionItem(badge, badge.label(), badge.tier(), badge.metric(), badge.target(), earnedAt != null,
                Math.min(progress.dayStreak(me), badge.target()), earnedAt);
    }
}
