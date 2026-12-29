package com.joutio.screen.view;

import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.valueobject.QuestionStatus;

/** Une question signalée dans la file du staff ; {@code reports} compte ses signalements ouverts et clos. */
public record StaffQuestionItem(QuestionIdentifier questionId, String text, TopicItem topic, QuestionStatus status, int openReports,
                                int reports) {}
