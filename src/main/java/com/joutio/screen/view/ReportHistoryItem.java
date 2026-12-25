package com.joutio.screen.view;

import com.joutio.moderation.valueobject.ReportStatus;
import java.time.Instant;

/** Les signalements déjà traités d'une question. */
public record ReportHistoryItem(int closedCount, ReportStatus lastOutcome, Instant lastReviewedAt) {}
