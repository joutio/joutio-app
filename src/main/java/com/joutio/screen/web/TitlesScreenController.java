package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.TitlesScreenService;
import com.joutio.screen.view.TitleSort;
import com.joutio.screen.view.TitlesScreen;
import com.joutio.topic.valueobject.TitleTier;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Tous les titres. */
@RestController
@RequiredArgsConstructor
class TitlesScreenController {

    private final TitlesScreenService titles;

    @GetMapping("/api/screens/titles")
    TitlesScreen titles(@RequestAttribute PlayerIdentifier me,
                        @RequestParam(required = false) @Nullable TitleTier tier,
                        @RequestParam(defaultValue = "RECENT") TitleSort sort,
                        @RequestParam(defaultValue = "0") @Min(0) int page,
                        @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return titles.of(me, tier, sort, page, size);
    }
}
