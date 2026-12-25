package com.joutio.screen.view;

import java.util.List;

/** Une question et tous ses signalements, du plus récent au plus ancien. */
public record AdminQuestionDossier(AdminQuestionRow question, List<AdminQuestionReportItem> reports) {}
