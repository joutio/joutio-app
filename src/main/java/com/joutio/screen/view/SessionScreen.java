package com.joutio.screen.view;

import com.joutio.shared.valueobject.Language;
import org.jspecify.annotations.Nullable;

/** L’entrée dans l’application. Sans {@code player} tant que le profil n’existe pas : le signal {@code PROFILE} dit de relire. */
public record SessionScreen(@Nullable PlayerCard player, Language language, @Nullable PremiumItem premium) {}
