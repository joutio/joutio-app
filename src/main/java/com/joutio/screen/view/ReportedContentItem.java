package com.joutio.screen.view;

import com.joutio.topic.valueobject.Choice;

/** La question telle qu'elle a été signalée, quand elle a changé depuis. */
public record ReportedContentItem(WorkshopQuestionView question, Choice correctAnswer) {}
