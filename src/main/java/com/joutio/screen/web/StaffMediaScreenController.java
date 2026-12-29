package com.joutio.screen.web;

import com.joutio.media.valueobject.MediaOrigin;
import com.joutio.screen.service.StaffMediaScreenService;
import com.joutio.screen.view.StaffMediaItem;
import com.joutio.screen.view.StaffMediaScreen;
import com.joutio.screen.view.StaffMediaSort;
import com.joutio.screen.view.StaffMediaUsage;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Modération › Médias, dans les apps. */
@RestController
@RequestMapping("/api/admin/screens/media")
@RequiredArgsConstructor
class StaffMediaScreenController {

    private final StaffMediaScreenService screens;

    @GetMapping("/objects")
    StaffMediaScreen staffMedia(@RequestParam(required = false) @Nullable @Size(max = 100) String q,
                                @RequestParam(required = false) @Nullable MediaOrigin origin,
                                @RequestParam(required = false) @Nullable StaffMediaUsage usage,
                                @RequestParam(defaultValue = "false") boolean deletedUploader,
                                @RequestParam(defaultValue = "RECENT") StaffMediaSort sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.media(q, origin, usage, deletedUploader, sort, page, size);
    }

    @GetMapping("/object")
    StaffMediaItem staffMediaObject(@RequestParam String key) {
        return screens.object(key);
    }
}
