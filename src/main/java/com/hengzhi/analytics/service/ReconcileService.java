package com.hengzhi.analytics.service;

import com.hengzhi.analytics.domain.DailyReport;
import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.repo.DailyReportRepository;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 日报核对：按门店、按天比较门店日报填报的营业额/订单数与已入库销售明细的汇总。
 * 日报和销售明细是两套独立数据，差额 = 日报值 − 销售明细汇总值。
 */
@Service
public class ReconcileService {

    public static final String MATCHED = "MATCHED";
    public static final String MISMATCH = "MISMATCH";
    public static final String NO_REPORT = "NO_REPORT";
    public static final String NO_SALES = "NO_SALES";

    private final DailyReportRepository dailyReportRepository;
    private final SalesRecordRepository salesRecordRepository;

    public ReconcileService(DailyReportRepository dailyReportRepository,
                            SalesRecordRepository salesRecordRepository) {
        this.dailyReportRepository = dailyReportRepository;
        this.salesRecordRepository = salesRecordRepository;
    }

    public ReconcileView reconcile(LocalDate from, LocalDate to, String store, boolean onlyMismatch) {
        AnalyticsService.validateRange(from, to);
        String storeFilter = AnalyticsService.normalize(store);

        Map<String, Row> rows = new TreeMap<>();

        for (DailyReport report : dailyReportRepository.findByReportDateBetweenOrderByReportDateDesc(from, to)) {
            if (storeFilter != null && !storeFilter.equals(report.getStoreName())) {
                continue;
            }
            Row row = rows.computeIfAbsent(key(report.getReportDate(), report.getStoreName()),
                    k -> new Row(report.getReportDate(), report.getStoreName()));
            row.reportedTurnover = report.getTurnover();
            row.reportedOrders = report.getOrderCount();
            row.remark = report.getRemark();
        }

        for (SalesRecord record : salesRecordRepository.findInRange(
                from.atStartOfDay(), to.plusDays(1).atStartOfDay())) {
            if (storeFilter != null && !storeFilter.equals(record.getStoreName())) {
                continue;
            }
            LocalDate day = record.getTradedAt().toLocalDate();
            Row row = rows.computeIfAbsent(key(day, record.getStoreName()),
                    k -> new Row(day, record.getStoreName()));
            row.hasSales = true;
            row.salesAmount = row.salesAmount.add(record.getAmount());
            row.salesOrders++;
        }

        List<ReconcileRow> all = new ArrayList<>();
        for (Row row : rows.values()) {
            all.add(toView(row));
        }
        all.sort(Comparator.comparing(ReconcileRow::date).reversed().thenComparing(ReconcileRow::storeName));

        int matched = 0;
        int mismatch = 0;
        int noReport = 0;
        int noSales = 0;
        BigDecimal reportedTotal = BigDecimal.ZERO;
        BigDecimal salesTotal = BigDecimal.ZERO;
        long reportedOrderTotal = 0;
        long salesOrderTotal = 0;
        for (ReconcileRow row : all) {
            switch (row.status()) {
                case MATCHED -> matched++;
                case MISMATCH -> mismatch++;
                case NO_REPORT -> noReport++;
                default -> noSales++;
            }
            if (row.reportedTurnover() != null) {
                reportedTotal = reportedTotal.add(row.reportedTurnover());
                reportedOrderTotal += row.reportedOrders();
            }
            salesTotal = salesTotal.add(row.salesAmount());
            salesOrderTotal += row.salesOrders();
        }

        List<ReconcileRow> shown = all;
        if (onlyMismatch) {
            shown = new ArrayList<>();
            for (ReconcileRow row : all) {
                if (!MATCHED.equals(row.status())) {
                    shown.add(row);
                }
            }
        }

        ReconcileSummary summary = new ReconcileSummary(
                all.size(), matched, mismatch, noReport, noSales,
                Money.of(reportedTotal), Money.of(salesTotal),
                Money.of(reportedTotal.subtract(salesTotal)),
                reportedOrderTotal, salesOrderTotal, reportedOrderTotal - salesOrderTotal);

        return new ReconcileView(from.toString(), to.toString(),
                storeFilter == null ? "" : storeFilter, onlyMismatch, !all.isEmpty(), summary, shown);
    }

    private ReconcileRow toView(Row row) {
        BigDecimal salesAmount = Money.of(row.salesAmount);
        boolean hasReport = row.reportedTurnover != null;
        if (!hasReport) {
            return new ReconcileRow(row.date.toString(), row.storeName, false,
                    null, null, salesAmount, row.salesOrders, null, null,
                    NO_REPORT, "未填报日报");
        }
        BigDecimal reported = Money.of(row.reportedTurnover);
        int reportedOrders = row.reportedOrders == null ? 0 : row.reportedOrders;
        BigDecimal turnoverDiff = Money.of(reported.subtract(salesAmount));
        long orderDiff = reportedOrders - row.salesOrders;
        if (!row.hasSales) {
            return new ReconcileRow(row.date.toString(), row.storeName, true,
                    reported, reportedOrders, salesAmount, 0, turnoverDiff, orderDiff,
                    NO_SALES, "无销售明细");
        }
        boolean same = turnoverDiff.compareTo(BigDecimal.ZERO) == 0 && orderDiff == 0;
        return new ReconcileRow(row.date.toString(), row.storeName, true,
                reported, reportedOrders, salesAmount, row.salesOrders, turnoverDiff, orderDiff,
                same ? MATCHED : MISMATCH, same ? "一致" : "有差额");
    }

    private static String key(LocalDate date, String storeName) {
        return date + "|" + storeName;
    }

    private static class Row {
        final LocalDate date;
        final String storeName;
        BigDecimal reportedTurnover;
        Integer reportedOrders;
        String remark;
        boolean hasSales;
        BigDecimal salesAmount = BigDecimal.ZERO;
        long salesOrders;

        Row(LocalDate date, String storeName) {
            this.date = date;
            this.storeName = storeName;
        }
    }

    public record ReconcileRow(
            String date,
            String storeName,
            boolean hasReport,
            BigDecimal reportedTurnover,
            Integer reportedOrders,
            BigDecimal salesAmount,
            long salesOrders,
            BigDecimal turnoverDiff,
            Long orderDiff,
            String status,
            String statusLabel
    ) {
    }

    public record ReconcileSummary(
            int totalRows,
            int matchedRows,
            int mismatchRows,
            int noReportRows,
            int noSalesRows,
            BigDecimal reportedTurnoverTotal,
            BigDecimal salesAmountTotal,
            BigDecimal turnoverDiffTotal,
            long reportedOrderTotal,
            long salesOrderTotal,
            long orderDiffTotal
    ) {
    }

    public record ReconcileView(
            String from,
            String to,
            String store,
            boolean onlyMismatch,
            boolean hasData,
            ReconcileSummary summary,
            List<ReconcileRow> rows
    ) {
    }
}
