package com.joutio.screen.service;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.service.TopicProgressService;
import com.joutio.progression.valueobject.UnlockedTitle;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.screen.view.*;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** Tous les titres du joueur. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TitlesScreenService {

    private final PlayerService players;
    private final LockerService lockers;
    private final TopicProgressService progress;
    private final TopicItemService topics;

    public TitlesScreen of(PlayerIdentifier me, @Nullable TitleTier tier, TitleSort sort, int page, int size) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        WornTitle worn = lockers.find(me).flatMap(Locker::title).orElse(null);
        Sort.Direction direction = sort == TitleSort.RECENT ? Sort.Direction.DESC : Sort.Direction.ASC;
        Page<UnlockedTitle> unlocked = progress.titles(me, tier, direction, page, size);
        Map<TopicIdentifier, TopicItem> named = topics.of(unlocked.getContent(), worn, language);
        SearchResponse<TitleItem> shape = SearchResponse.of(unlocked, title -> TopicItemService.title(title, named));
        return new TitlesScreen(
                TopicItemService.equipped(worn, named),
                new SearchResponse<>(shape.content(), shape.pageNumber(), shape.pageSize(), shape.totalElements(), shape.totalPages(),
                        List.of(new SearchResponse.SortResponse("unlockedAt", direction)), shape.first(), shape.last(), shape.empty()));
    }
}
