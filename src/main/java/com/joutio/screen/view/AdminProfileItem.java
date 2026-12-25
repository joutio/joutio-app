package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Le profil public d'un joueur, tel que la console le contrôle. */
public record AdminProfileItem(PlayerCard player, @Nullable String bio, @Nullable String country, @Nullable String bannerUrl) {}
