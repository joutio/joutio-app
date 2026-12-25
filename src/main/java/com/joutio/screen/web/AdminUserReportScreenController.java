package com.joutio.screen.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.moderation.valueobject.ReportQueue;
import com.joutio.moderation.valueobject.ReportSort;
import com.joutio.screen.service.AdminUserReportScreenService;
import com.joutio.screen.view.AdminUserRow;
import com.joutio.screen.view.UserReportStats;

/** Les joueurs signalés dans la console. */
@RestController
@RequestMapping("/api/admin/user-reports")
@RequiredArgsConstructor
class AdminUserReportScreenController {

    private final AdminUserReportScreenService screens;

    @GetMapping
    SearchResponse<AdminUserRow> reports(@RequestParam(required = false) ReportQueue queue,
                                         @RequestParam(required = false) Boolean suspendedOnly,
                                         @RequestParam(required = false) ReportSort sort,
                                         @RequestParam(defaultValue = "0") @Min(0) int page,
                                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return screens.queue(queue == null ? ReportQueue.OPEN : queue, sort == null ? ReportSort.RECENT_REPORT : sort,
                Boolean.TRUE.equals(suspendedOnly), page, size);
    }

    @GetMapping("/stats")
    UserReportStats stats() {
        return screens.stats();
    }
}
