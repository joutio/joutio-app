package com.joutio.media.web;

import com.joutio.media.identifier.MediaAssetIdentifier;
import com.joutio.media.service.MediaInventoryService;
import com.joutio.media.service.MediaService;
import com.joutio.media.valueobject.AdminMediaDeleteResult;
import com.joutio.media.valueobject.AdminMediaObjects;
import com.joutio.media.valueobject.AdminMediaOrphans;
import com.joutio.media.valueobject.AdminMediaPurge;
import com.joutio.media.valueobject.AdminMediaStats;
import com.joutio.media.valueobject.AdminMediaUsagePage;
import com.joutio.media.valueobject.MediaOrigin;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
class AdminMediaController {

    private final MediaInventoryService inventory;
    private final MediaService media;

    @GetMapping("/api/admin/media/objects")
    AdminMediaObjects objects(@RequestParam(required = false) MediaOrigin origin,
                              @RequestParam(required = false) String q,
                              @RequestParam(required = false) String cursor,
                              @RequestParam(defaultValue = "50") int size) {
        return inventory.objects(origin, q, cursor, size);
    }

    @GetMapping("/api/admin/media/orphans")
    AdminMediaOrphans orphans() {
        return inventory.orphans();
    }

    @GetMapping("/api/admin/media/stats")
    AdminMediaStats stats() {
        return inventory.stats();
    }

    @GetMapping("/api/admin/media/usage")
    AdminMediaUsagePage usage(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return inventory.usage(page, size);
    }

    @DeleteMapping("/api/admin/media/objects")
    AdminMediaDeleteResult deleteObject(@RequestParam String key, @RequestParam(defaultValue = "false") boolean force) {
        return inventory.deleteObject(key, force);
    }

    @DeleteMapping("/api/admin/media/assets/{mediaId}")
    AdminMediaDeleteResult deleteAsset(@PathVariable MediaAssetIdentifier mediaId) {
        media.delete(mediaId);
        return new AdminMediaDeleteResult(0, 1);
    }

    @PostMapping("/api/admin/media/purge-orphans")
    AdminMediaPurge purgeOrphans() {
        return inventory.purgeOrphans();
    }
}
