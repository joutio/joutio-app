package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicCategory;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** La fiche d'un sujet publié, vue par le joueur. */
public record TopicScreen(TopicIdentifier topicId, String name, @Nullable String description, TopicCategory category, @Nullable String bannerUrl,
                          @Nullable String pictogramUrl, boolean official, boolean closed, int followers, int questions, boolean following,
                          @Nullable TeamRole role, MasteryItem mastery, int playedQuestions, List<LeaderboardRowItem> leaderboard,
                          @Nullable LeaderboardRowItem me, List<MatchItem> recentGames, List<TopicTitleItem> titles) {}
