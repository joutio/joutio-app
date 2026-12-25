package com.joutio.screen.view;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.QuestionContent;
import org.jspecify.annotations.Nullable;
import java.util.Map;

/** La question telle qu'elle a été jouée, dans la console. */
public record QuestionReportSnapshot(Map<Language, QuestionContent> contents, Choice correctAnswer, @Nullable String imageUrl) {}
