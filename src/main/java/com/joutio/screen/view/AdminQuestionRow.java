package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Une question dans la console, avec le nom français de son sujet. */
public record AdminQuestionRow(EditorQuestion question, @Nullable String topicName) {}
