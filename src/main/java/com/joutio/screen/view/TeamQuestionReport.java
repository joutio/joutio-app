package com.joutio.screen.view;

import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.moderation.valueobject.QuestionReportReason;
import com.joutio.shared.valueobject.Language;
import com.joutio.moderation.valueobject.ReportStatus;
import org.jspecify.annotations.Nullable;
import java.time.Instant;
import java.util.Set;

/** Un signalement tel que l'équipe du sujet le lit, sans son auteur. */
public record TeamQuestionReport(QuestionReportIdentifier reportId, Set<QuestionReportReason> reasons, @Nullable String comment,
                                 Language language, QuestionReportSnapshot snapshot, ReportStatus status, Instant createdAt,
                                 @Nullable Instant reviewedAt, @Nullable String resolutionNote) {}
