package com.joutio.notification.valueobject;

/** Ce qu'annonce une notification ; sa catégorie de préférence en découle. */
public enum NotificationType {
    FOLLOW, CHALLENGE_RECEIVED, CHALLENGE_DECLINED, CHALLENGE_ACCEPTED, WIZZ, QUESTION_REPORTED, TOPIC_UNPUBLISHED, TOPIC_MEMBER_ADDED, ACCOUNT_SUSPENDED;

    /** @param rematch l'invitation est une revanche */
    public NotificationCategory category(boolean rematch) {
        return switch (this) {
            case FOLLOW -> NotificationCategory.FOLLOW;
            case CHALLENGE_RECEIVED -> rematch ? NotificationCategory.REMATCH : NotificationCategory.ROOM;
            case CHALLENGE_DECLINED, CHALLENGE_ACCEPTED, WIZZ -> NotificationCategory.ROOM;
            case QUESTION_REPORTED, TOPIC_UNPUBLISHED, TOPIC_MEMBER_ADDED -> NotificationCategory.QUESTION;
            case ACCOUNT_SUSPENDED -> NotificationCategory.ACCOUNT;
        };
    }

    /** Écrite quelles que soient les préférences. */
    public boolean mandatory() {
        return this == ACCOUNT_SUSPENDED || this == TOPIC_UNPUBLISHED;
    }

    /** Ne garde jamais son auteur : le signalant n'est pas révélé. */
    public boolean anonymous() {
        return this == QUESTION_REPORTED;
    }

    /** Part aussi sur le téléphone. */
    public boolean pushed() {
        return this == CHALLENGE_RECEIVED || this == WIZZ || this == TOPIC_MEMBER_ADDED;
    }
}
