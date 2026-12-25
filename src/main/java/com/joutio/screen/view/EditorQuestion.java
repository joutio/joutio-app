package com.joutio.screen.view;

import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.Choice;
import org.jspecify.annotations.Nullable;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.QuestionContent;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.SuspensionReason;
import java.time.Instant;
import java.util.Map;

/** Une question avec tout ce que la console en montre. */
public record EditorQuestion(QuestionIdentifier questionId, TopicIdentifier topicId, Map<Language, QuestionContent> contents,
                             Choice correctAnswer, @Nullable String imageUrl, QuestionStatus status, @Nullable Difficulty difficulty,
                             boolean suspended, @Nullable SuspensionReason suspensionReason, @Nullable String suspensionNote,
                             @Nullable Instant suspendedAt, @Nullable Instant reinstatedAt, boolean archived, @Nullable String archiveNote,
                             @Nullable Instant archivedAt, @Nullable Instant restoredAt, int openReportCount, int totalReportCount,
                             @Nullable Instant lastReportedAt, Instant createdAt, Instant updatedAt, PlayerIdentifier creatorId,
                             @Nullable String rejectionReason) {

    public static EditorQuestion of(Question question, int open, int total, @Nullable Instant lastReportedAt) {
        return new EditorQuestion(question.getId(), question.getTopic().getId(), QuestionContent.of(question.getWordings()),
                question.getCorrect(), question.getImageUrl(), question.getStatus(), question.getDifficulty(),
                question.getStatus() == QuestionStatus.SUSPENDED, question.getSuspensionReason(), question.getSuspensionNote(),
                question.getSuspendedAt(), question.getReinstatedAt(), question.getStatus() == QuestionStatus.ARCHIVED,
                question.getArchiveNote(), question.getArchivedAt(), question.getRestoredAt(), open, total, lastReportedAt,
                question.getCreatedAt(), question.getUpdatedAt(), question.getCreator().getId(), question.getRejectionReason());
    }
}
