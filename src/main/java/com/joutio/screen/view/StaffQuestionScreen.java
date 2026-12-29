package com.joutio.screen.view;

import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.QuestionAction;
import com.joutio.topic.valueobject.QuestionStatus;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Le dossier d'une question pour le staff ; {@code reports} : les ouverts d'abord, chacun du plus récent au plus ancien. */
public record StaffQuestionScreen(TopicItem topic, WorkshopQuestionView question, Choice correctAnswer, QuestionStatus status,
                                  Set<QuestionAction> actions, @Nullable ReportedContentItem reported, List<StaffReportItem> reports,
                                  List<ReasonCountItem> reasons, @Nullable ReportHistoryItem history) {}
