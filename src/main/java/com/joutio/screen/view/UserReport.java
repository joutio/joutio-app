package com.joutio.screen.view;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.moderation.valueobject.ReportContext;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Un signalement reçu par un joueur ; {@code snapshot} est le pseudonyme qu'il portait alors. */
public record UserReport(PlayerReportIdentifier reportId, ReportedPlayerIdentifier threadId, PlayerIdentifier targetUserId,
                         PlayerIdentifier reporterId, Set<PlayerReportReason> reasons, @Nullable String comment, ReportContext context,
                         @Nullable GameIdentifier gameId, String snapshot, ReportStatus status, Instant createdAt,
                         @Nullable PlayerIdentifier reviewedBy, @Nullable Instant reviewedAt, @Nullable String resolutionNote) {}
