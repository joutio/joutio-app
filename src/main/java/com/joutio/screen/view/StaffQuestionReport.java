package com.joutio.screen.view;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jspecify.annotations.Nullable;

/** Un signalement tel que le staff le lit : avec son auteur et celui de la décision. */
public record StaffQuestionReport(PlayerIdentifier reporterId, @Nullable PlayerIdentifier reviewedBy, TeamQuestionReport report) {}
