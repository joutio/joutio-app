package com.joutio.screen.web;

import com.joutio.identity.valueobject.AccountStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.AdminUserScreenService;
import com.joutio.screen.view.AdminUserDossier;
import com.joutio.screen.view.AdminUserRow;
import com.joutio.shared.valueobject.SearchResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Les comptes dans la console. */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
class AdminUserScreenController {

    private final AdminUserScreenService screens;

    @GetMapping
    SearchResponse<AdminUserRow> users(@RequestParam(required = false) @Nullable @Size(max = 100) String q,
                                       @RequestParam(required = false) @Nullable AccountStatus status,
                                       @RequestParam(required = false) @Nullable Boolean reportedOnly,
                                       @RequestParam(defaultValue = "0") @Min(0) int page,
                                       @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return screens.users(q, status, Boolean.TRUE.equals(reportedOnly), page, size);
    }

    @GetMapping("/{userId}")
    AdminUserDossier dossier(@PathVariable PlayerIdentifier userId) {
        return screens.dossier(userId);
    }
}
