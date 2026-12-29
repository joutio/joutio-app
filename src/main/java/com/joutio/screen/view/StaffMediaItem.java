package com.joutio.screen.view;

import com.joutio.media.valueobject.MediaOrigin;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Une image stockée ; sans origine, elle n'est ni un envoi ni une image de départ. */
public record StaffMediaItem(String key, @Nullable MediaOrigin origin, String url, long sizeBytes, Instant lastModified, long shown,
                             List<StaffMediaUploader> uploaders) {}
