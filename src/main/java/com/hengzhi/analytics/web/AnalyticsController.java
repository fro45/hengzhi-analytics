package com.hengzhi.analytics.web;

import com.hengzhi.analytics.service.AnalyticsService;
import com.hengzhi.analytics.service.ExportService;
import com.hengzhi.analytics.service.ReconcileService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final ExportService exportService;
    private final ReconcileService reconcileService;

    public AnalyticsController(AnalyticsService analyticsService, ExportService exportService,
                               ReconcileService reconcileService) {
        this.analyticsService = analyticsService;
        this.exportService = exportService;
        this.reconcileService = reconcileService;
    }

    @GetMapping("/dashboard")
    public AnalyticsService.DashboardView dashboard(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String store,
            @RequestParam(required = false) String category) {
        return analyticsService.dashboard(from, to, store, category);
    }

    @GetMapping("/filters")
    public AnalyticsService.FilterOptions filters() {
        return analyticsService.filterOptions();
    }

    @GetMapping("/reconcile")
    public ReconcileService.ReconcileView reconcile(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String store,
            @RequestParam(required = false, defaultValue = "false") boolean onlyMismatch) {
        return reconcileService.reconcile(from, to, store, onlyMismatch);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String store,
            @RequestParam(required = false) String category) {
        byte[] csv = exportService.exportSalesCsv(from, to, store, category);
        String filename = "经营明细_" + from + "_" + to + ".csv";
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv);
    }
}
