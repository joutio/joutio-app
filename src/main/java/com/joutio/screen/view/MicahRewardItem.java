package com.joutio.screen.view;

/** La récompense Micah : le badge qui la débloque avec sa progression, débloquée ou non, portée ou non. */
public record MicahRewardItem(BadgeCollectionItem badge, boolean unlocked, boolean worn) {}
