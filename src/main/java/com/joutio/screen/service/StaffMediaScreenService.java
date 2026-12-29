package com.joutio.screen.service;

import com.joutio.media.service.MediaInventoryService;
import com.joutio.media.valueobject.AdminMediaObject;
import com.joutio.media.valueobject.MediaInventory;
import com.joutio.media.valueobject.MediaOrigin;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.StaffMediaItem;
import com.joutio.screen.view.StaffMediaScreen;
import com.joutio.screen.view.StaffMediaSort;
import com.joutio.screen.view.StaffMediaUploader;
import com.joutio.screen.view.StaffMediaUsage;
import com.joutio.shared.valueobject.SearchResponse;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

/**
 * Modération › Médias : les images stockées, avec leurs envoyeurs. Trier et compter demandent de lire tout le stockage avant de
 * paginer.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class StaffMediaScreenService {

    private final MediaInventoryService inventory;
    private final PlayerService players;
    private final PlayerCardService cards;

    /** Tout se cumule. La recherche lit la clé et le pseudonyme des envoyeurs. */
    public StaffMediaScreen media(@Nullable String text, @Nullable MediaOrigin origin, @Nullable StaffMediaUsage usage,
                                  boolean deletedUploader, StaffMediaSort sort, int page, int size) {
        MediaInventory stored = inventory.inventory();
        String needle = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        Map<PlayerIdentifier, Player> profiles = needle.isEmpty() && !deletedUploader ? Map.of() : players.byId(uploaders(stored.objects()));
        List<AdminMediaObject> found = stored.objects().stream()
                .filter(object -> origin == null || origin.holds(object.key()))
                .filter(object -> usage == null || shown(object) == (usage == StaffMediaUsage.SHOWN))
                .filter(object -> !deletedUploader || uploaders(object).anyMatch(id -> !profiles.containsKey(id)))
                .filter(object -> needle.isEmpty() || matches(object, needle, profiles))
                .sorted(order(sort))
                .toList();
        Pageable requested = PageRequest.of(page, size);
        List<AdminMediaObject> content = found.stream().skip(requested.getOffset()).limit(size).toList();
        Map<PlayerIdentifier, PlayerCard> shownCards = cards.of(uploaders(content));
        Page<AdminMediaObject> result = new PageImpl<>(content, requested, found.size());
        return new StaffMediaScreen(SearchResponse.of(result, object -> item(object, shownCards)), stored.truncated());
    }

    public StaffMediaItem object(String key) {
        AdminMediaObject object = inventory.object(key);
        return item(object, cards.of(uploaders(List.of(object))));
    }

    private static StaffMediaItem item(AdminMediaObject object, Map<PlayerIdentifier, PlayerCard> cards) {
        MediaOrigin origin = Arrays.stream(MediaOrigin.values()).filter(it -> it.holds(object.key())).findFirst().orElse(null);
        return new StaffMediaItem(object.key(), origin, object.url(), object.sizeBytes(), object.lastModified(), references(object),
                uploaders(object).map(id -> new StaffMediaUploader(id, cards.get(id))).toList());
    }

    private static boolean matches(AdminMediaObject object, String needle, Map<PlayerIdentifier, Player> profiles) {
        return object.key().toLowerCase(Locale.ROOT).contains(needle) || uploaders(object)
                .map(profiles::get)
                .anyMatch(player -> player != null && player.getPseudonym().pseudonym().toLowerCase(Locale.ROOT).contains(needle));
    }

    private static Comparator<AdminMediaObject> order(StaffMediaSort sort) {
        Comparator<AdminMediaObject> order = switch (sort) {
            case RECENT -> Comparator.comparing(AdminMediaObject::lastModified).reversed();
            case OLDEST -> Comparator.comparing(AdminMediaObject::lastModified);
            case HEAVIEST -> Comparator.comparingLong(AdminMediaObject::sizeBytes).reversed();
            case LIGHTEST -> Comparator.comparingLong(AdminMediaObject::sizeBytes);
        };
        return order.thenComparing(AdminMediaObject::key);
    }

    private static long references(AdminMediaObject object) {
        Long count = object.referenceCount();
        return count == null ? 0 : count;
    }

    private static boolean shown(AdminMediaObject object) {
        return references(object) > 0;
    }

    private static Stream<PlayerIdentifier> uploaders(AdminMediaObject object) {
        return object.uploaders().stream().map(account -> new PlayerIdentifier(account.id()));
    }

    private static Set<PlayerIdentifier> uploaders(Collection<AdminMediaObject> objects) {
        return objects.stream().flatMap(StaffMediaScreenService::uploaders).collect(Collectors.toSet());
    }
}
