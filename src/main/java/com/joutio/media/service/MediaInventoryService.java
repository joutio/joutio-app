package com.joutio.media.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.media.aggregate.MediaAsset;
import com.joutio.media.event.MediaEvent.MediaObjectDeleted;
import com.joutio.media.spi.ImageUsage;
import com.joutio.media.valueobject.AdminMediaAsset;
import com.joutio.media.valueobject.AdminMediaDeleteResult;
import com.joutio.media.valueobject.AdminMediaObject;
import com.joutio.media.valueobject.AdminMediaObjects;
import com.joutio.media.valueobject.AdminMediaOrphans;
import com.joutio.media.valueobject.AdminMediaPurge;
import com.joutio.media.valueobject.AdminMediaStats;
import com.joutio.media.valueobject.AdminMediaUsage;
import com.joutio.media.valueobject.AdminMediaUsagePage;
import com.joutio.media.valueobject.MediaInventory;
import com.joutio.media.valueobject.MediaOrigin;
import com.joutio.media.valueobject.StoredObject;
import com.joutio.media.valueobject.StoredPage;
import com.joutio.shared.exception.Problem;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

/**
 * L'inventaire du stockage pour la console, rapproché des lignes et de ce que les modules affichent. Un orphelin est un envoi
 * sans ligne, que personne n'affiche, et vieux de plus d'une heure : un envoi en cours n'est jamais purgé. Les images de départ
 * n'ont pas de ligne et ne sont pas des orphelins.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MediaInventoryService {

    private static final int DEFAULT_SIZE = 50;
    private static final int MAX_SIZE = 200;
    private static final int SCAN_PAGE_SIZE = 1000;
    private static final int MAX_SCAN_PAGES = 50;
    private static final Duration UPLOAD_IN_PROGRESS = Duration.ofHours(1);

    private final MediaService media;
    private final StorageService storage;
    private final List<ImageUsage> usages;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    /** La recherche filtre la page lue. */
    public AdminMediaObjects objects(@Nullable MediaOrigin origin, @Nullable String search, @Nullable String cursor, int size) {
        StoredPage page = storage.list(origin == null ? null : origin.prefix(), cursor == null || cursor.isBlank() ? null : cursor, sized(size));
        String needle = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
        List<StoredObject> found = page.objects().stream().filter(object -> object.key().toLowerCase(Locale.ROOT).contains(needle)).toList();
        Map<String, List<MediaAsset>> rows = media.stored(keys(found)).stream().collect(Collectors.groupingBy(MediaAsset::getObjectKey));
        return new AdminMediaObjects(described(found, rows), page.nextCursor());
    }

    /** Tout le stockage, pour l'écran qui cherche, filtre et trie. */
    public MediaInventory inventory() {
        Map<String, List<MediaAsset>> rows = media.all().stream().collect(Collectors.groupingBy(MediaAsset::getObjectKey));
        Scan scan = scan();
        return new MediaInventory(described(scan.objects(), rows), scan.truncated());
    }

    public AdminMediaObject object(String key) {
        StoredObject stored = storage.list(key, null, 1).objects().stream()
                .filter(object -> object.key().equals(key))
                .findFirst()
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:bff:media:objectNotFound",
                        "No stored object matches this key", Map.of("objectKey", key)));
        return described(List.of(stored), Map.of(key, media.stored(List.of(key)))).getFirst();
    }

    public AdminMediaStats stats() {
        // Les lignes sont lues avant le stockage : un envoi fait entre les deux ne passe pas pour une ligne sans objet.
        List<MediaAsset> rows = media.all();
        Scan scan = scan();
        List<StoredObject> orphans = unused(unrecorded(scan, rows));
        List<AdminMediaStats.BucketStats> buckets = scan.objects().stream()
                .collect(Collectors.groupingBy(object -> MediaOrigin.labelOf(object.key())))
                .entrySet().stream()
                .map(entry -> new AdminMediaStats.BucketStats(entry.getKey(), entry.getValue().size(), bytes(entry.getValue())))
                .sorted(Comparator.comparing(AdminMediaStats.BucketStats::origin))
                .toList();
        var assets = new AdminMediaStats.AssetStats(rows.size(), rows.stream().mapToLong(MediaAsset::getSizeBytes).sum(),
                rows.stream().map(row -> row.getUploadedBy().getId()).distinct().count());
        return new AdminMediaStats(buckets, assets, orphans.size(), bytes(orphans), dangling(scan, rows).size(), scan.truncated());
    }

    /** Les objets orphelins, et les lignes dont l'objet n'existe plus. */
    public AdminMediaOrphans orphans() {
        List<MediaAsset> rows = media.all();
        Scan scan = scan();
        List<AdminMediaObject> objects = unused(unrecorded(scan, rows)).stream().map(object -> described(object, List.of(), 0)).toList();
        List<AdminMediaAsset> assets = dangling(scan, rows).stream()
                .map(row -> new AdminMediaAsset(row.getId(), row.getObjectKey(), row.getUrl(), row.getUploadedBy().getId(), row.getSizeBytes(),
                        row.getCreatedAt()))
                .toList();
        return new AdminMediaOrphans(objects, assets);
    }

    /** Par joueur, les plus gros d'abord. */
    public AdminMediaUsagePage usage(int page, int size) {
        List<AdminMediaUsage> all = media.all().stream()
                .collect(Collectors.groupingBy(row -> row.getUploadedBy().getId()))
                .entrySet().stream()
                .map(entry -> new AdminMediaUsage(entry.getKey(), entry.getValue().size(),
                        entry.getValue().stream().mapToLong(MediaAsset::getSizeBytes).sum()))
                .sorted(Comparator.comparingLong(AdminMediaUsage::bytes).reversed()
                        .thenComparing((AdminMediaUsage usage) -> usage.uploadedBy().id().toString()))
                .toList();
        int number = Math.max(page, 0);
        int length = sized(size);
        List<AdminMediaUsage> content = all.stream().skip((long) number * length).limit(length).toList();
        int pages = (all.size() + length - 1) / length;
        return new AdminMediaUsagePage(content, number, length, all.size(), pages, number == 0, number >= pages - 1);
    }

    /** Un objet encore affiché n'est supprimé qu'avec {@code force} ; ses lignes partent avec lui. */
    public AdminMediaDeleteResult deleteObject(String key, boolean force) {
        if (key.isBlank()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:bff:media:invalidAdminRequest", "The object key is required");
        }
        List<MediaAsset> rows = media.stored(List.of(key));
        boolean exists = storage.exists(key);
        if (rows.isEmpty() && !exists) {
            throw new Problem(HttpStatus.NOT_FOUND, "urn:joutio:bff:media:objectNotFound", "No stored object or asset matches this key",
                    Map.of("objectKey", key));
        }
        String url = storage.urlOf(key);
        long references = references(List.of(new StoredObject(key, 0, Instant.EPOCH))).getOrDefault(url, 0L);
        if (references > 0 && !force) {
            throw new Problem(HttpStatus.CONFLICT, "urn:joutio:bff:media:referenced",
                    "The object is still referenced; use force=true to delete it anyway", Map.of("objectKey", key, "references", references));
        }
        if (exists) {
            storage.delete(key);
        }
        media.discard(rows);
        // Hors transaction : le stockage ne se valide pas, l'écouteur part aussitôt.
        events.publishEvent(new MediaObjectDeleted(key));
        log.info("Media object {} deleted by the staff: {} row(s), force={}", key, rows.size(), force);
        return new AdminMediaDeleteResult(exists ? 1 : 0, rows.size());
    }

    /** Supprime les objets orphelins et les lignes sans objet. */
    public AdminMediaPurge purgeOrphans() {
        List<MediaAsset> rows = media.all();
        Scan scan = scan();
        List<StoredObject> unrecorded = unrecorded(scan, rows);
        List<StoredObject> orphans = unused(unrecorded);
        orphans.forEach(object -> storage.delete(object.key()));
        List<MediaAsset> dangling = dangling(scan, rows);
        media.discard(dangling);
        int skipped = unrecorded.size() - orphans.size();
        log.info("Media purge: {} object(s), {} row(s), {} object(s) still shown", orphans.size(), dangling.size(), skipped);
        return new AdminMediaPurge(orphans.size(), dangling.size(), skipped);
    }

    private record Scan(List<StoredObject> objects, boolean truncated) {}

    private Scan scan() {
        List<StoredObject> objects = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            StoredPage page = storage.list(null, cursor, SCAN_PAGE_SIZE);
            objects.addAll(page.objects());
            cursor = page.nextCursor();
        } while (cursor != null && ++pages < MAX_SCAN_PAGES);
        return new Scan(objects, cursor != null);
    }

    /** Les envois assez vieux pour être terminés, qu'aucune ligne ne désigne. */
    private List<StoredObject> unrecorded(Scan scan, List<MediaAsset> rows) {
        Set<String> recorded = rows.stream().map(MediaAsset::getObjectKey).collect(Collectors.toSet());
        Instant finished = clock.instant().minus(UPLOAD_IN_PROGRESS);
        return scan.objects().stream()
                .filter(object -> MediaOrigin.UPLOAD.holds(object.key()))
                .filter(object -> !recorded.contains(object.key()))
                .filter(object -> object.lastModified().isBefore(finished))
                .toList();
    }

    private List<StoredObject> unused(List<StoredObject> objects) {
        Map<String, Long> references = references(objects);
        return objects.stream().filter(object -> !references.containsKey(storage.urlOf(object.key()))).toList();
    }

    /** Sur un parcours tronqué, rien ne dit qu'un objet manque. */
    private static List<MediaAsset> dangling(Scan scan, List<MediaAsset> rows) {
        if (scan.truncated()) {
            return List.of();
        }
        Set<String> present = scan.objects().stream().map(StoredObject::key).collect(Collectors.toSet());
        return rows.stream().filter(row -> !present.contains(row.getObjectKey())).toList();
    }

    /** Le nombre d'affichages de chaque adresse affichée. */
    private Map<String, Long> references(List<StoredObject> objects) {
        if (objects.isEmpty()) {
            return Map.of();
        }
        List<String> urls = objects.stream().map(object -> storage.urlOf(object.key())).toList();
        // Par lots : une requête n'accepte qu'un nombre borné de paramètres.
        return IntStream.iterate(0, start -> start < urls.size(), start -> start + SCAN_PAGE_SIZE)
                .mapToObj(start -> urls.subList(start, Math.min(start + SCAN_PAGE_SIZE, urls.size())))
                .flatMap(batch -> usages.stream().flatMap(usage -> usage.used(batch).stream()))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    }

    private List<AdminMediaObject> described(List<StoredObject> objects, Map<String, List<MediaAsset>> rows) {
        Map<String, Long> references = references(objects);
        return objects.stream()
                .map(object -> described(object, rows.getOrDefault(object.key(), List.of()), references.getOrDefault(storage.urlOf(object.key()), 0L)))
                .toList();
    }

    private AdminMediaObject described(StoredObject object, List<MediaAsset> rows, long references) {
        List<AccountIdentifier> uploaders = rows.stream().map(row -> row.getUploadedBy().getId()).distinct().toList();
        return new AdminMediaObject(object.key(), MediaOrigin.labelOf(object.key()), storage.urlOf(object.key()), object.sizeBytes(),
                object.lastModified(), rows.size(), uploaders, references);
    }

    private static Collection<String> keys(List<StoredObject> objects) {
        return objects.stream().map(StoredObject::key).toList();
    }

    private static long bytes(List<StoredObject> objects) {
        return objects.stream().mapToLong(StoredObject::sizeBytes).sum();
    }

    private static int sized(int requested) {
        return requested <= 0 ? DEFAULT_SIZE : Math.min(requested, MAX_SIZE);
    }
}
