package com.hengzhi.analytics.service;

import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import com.hengzhi.analytics.repo.StoreRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

@Service
public class AnalyticsService {

    private static final BigDecimal DROP_THRESHOLD = new BigDecimal("0.40");
    private static final BigDecimal KEEP_RATIO = new BigDecimal("0.60");

    private final SalesRecordRepository salesRecordRepository;
    private final StoreRepository storeRepository;

    public AnalyticsService(SalesRecordRepository salesRecordRepository, StoreRepository storeRepository) {
        this.salesRecordRepository = salesRecordRepository;
        this.storeRepository = storeRepository;
    }

    public DashboardView dashboard(LocalDate from, LocalDate to) {
        return dashboard(from, to, null, null);
    }

    public DashboardView dashboard(LocalDate from, LocalDate to, String store, String category) {
        validateRange(from, to);
        String storeFilter = normalize(store);
        String categoryFilter = normalize(category);

        List<SalesRecord> inRange = filter(salesRecordRepository.findInRange(
                from.atStartOfDay(), to.plusDays(1).atStartOfDay()), storeFilter, categoryFilter);

        BigDecimal salesAmount = BigDecimal.ZERO;
        for (SalesRecord record : inRange) {
            salesAmount = salesAmount.add(record.getAmount());
        }
        salesAmount = Money.of(salesAmount);
        long orderCount = inRange.size();
        BigDecimal avgOrderValue = Money.divide(salesAmount, orderCount);

        Map<String, StoreAgg> storeMap = new LinkedHashMap<>();
        Map<String, BigDecimal> categoryMap = new LinkedHashMap<>();
        Map<String, ProductAgg> productMap = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> dailyMap = new TreeMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            dailyMap.put(day, BigDecimal.ZERO);
        }

        for (SalesRecord record : inRange) {
            StoreAgg storeAgg = storeMap.computeIfAbsent(record.getStoreName(), StoreAgg::new);
            storeAgg.amount = storeAgg.amount.add(record.getAmount());
            storeAgg.orders++;
            categoryMap.merge(record.getCategory(), record.getAmount(), BigDecimal::add);
            String productKey = record.getProductName() + "\u0000" + record.getCategory();
            ProductAgg productAgg = productMap.computeIfAbsent(productKey,
                    key -> new ProductAgg(record.getProductName(), record.getCategory()));
            productAgg.amount = productAgg.amount.add(record.getAmount());
            productAgg.quantity = productAgg.quantity.add(record.getQuantity());
            productAgg.orders++;
            LocalDate day = record.getTradedAt().toLocalDate();
            dailyMap.merge(day, record.getAmount(), BigDecimal::add);
        }

        List<StoreRank> ranking = new ArrayList<>();
        for (StoreAgg agg : storeMap.values()) {
            ranking.add(new StoreRank(agg.name, Money.of(agg.amount), agg.orders,
                    Money.divide(agg.amount, agg.orders)));
        }
        ranking.sort(Comparator.comparing(StoreRank::amount).reversed().thenComparing(StoreRank::storeName));

        List<CategoryShare> categories = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : categoryMap.entrySet()) {
            BigDecimal amount = Money.of(entry.getValue());
            categories.add(new CategoryShare(entry.getKey(), amount, Money.ratio(amount, salesAmount)));
        }
        categories.sort(Comparator.comparing(CategoryShare::amount).reversed());

        List<ProductAgg> products = new ArrayList<>(productMap.values());
        products.sort(Comparator.comparing((ProductAgg p) -> p.amount).reversed()
                .thenComparing(p -> p.productName));
        List<ProductRank> productRanking = new ArrayList<>();
        int rank = 1;
        for (ProductAgg agg : products) {
            BigDecimal amount = Money.of(agg.amount);
            productRanking.add(new ProductRank(rank++, agg.productName, agg.category, amount,
                    agg.quantity, agg.orders, Money.ratio(amount, salesAmount)));
        }

        List<DailyPoint> trend = new ArrayList<>();
        for (Map.Entry<LocalDate, BigDecimal> entry : dailyMap.entrySet()) {
            trend.add(new DailyPoint(entry.getKey().toString(), Money.of(entry.getValue())));
        }

        List<Anomaly> anomalies = detectAnomalies(from, to, storeFilter, categoryFilter);

        return new DashboardView(
                from.toString(),
                to.toString(),
                storeFilter == null ? "" : storeFilter,
                categoryFilter == null ? "" : categoryFilter,
                orderCount > 0,
                salesAmount,
                orderCount,
                avgOrderValue,
                ranking,
                categories,
                productRanking,
                trend,
                anomalies
        );
    }

    public List<SalesRecord> recordsInRange(LocalDate from, LocalDate to) {
        return recordsInRange(from, to, null, null);
    }

    public List<SalesRecord> recordsInRange(LocalDate from, LocalDate to, String store, String category) {
        validateRange(from, to);
        return filter(salesRecordRepository.findInRange(from.atStartOfDay(), to.plusDays(1).atStartOfDay()),
                normalize(store), normalize(category));
    }

    public FilterOptions filterOptions() {
        Set<String> stores = new LinkedHashSet<>();
        for (Store store : storeRepository.findAllByOrderByCodeAsc()) {
            stores.add(store.getName());
        }
        stores.addAll(salesRecordRepository.findDistinctStoreNames());
        Set<String> categories = new TreeSet<>(salesRecordRepository.findDistinctCategories());
        return new FilterOptions(new ArrayList<>(stores), new ArrayList<>(categories));
    }

    public List<Anomaly> detectAnomalies(LocalDate from, LocalDate to) {
        return detectAnomalies(from, to, null, null);
    }

    public List<Anomaly> detectAnomalies(LocalDate from, LocalDate to, String store, String category) {
        String storeFilter = normalize(store);
        String categoryFilter = normalize(category);
        LocalDate lookbackStart = from.minusDays(7);
        List<SalesRecord> window = filter(salesRecordRepository.findInRange(
                lookbackStart.atStartOfDay(), to.plusDays(1).atStartOfDay()), storeFilter, categoryFilter);

        Map<String, Map<LocalDate, BigDecimal>> dailyByStore = new LinkedHashMap<>();
        for (SalesRecord record : window) {
            dailyByStore
                    .computeIfAbsent(record.getStoreName(), key -> new TreeMap<>())
                    .merge(record.getTradedAt().toLocalDate(), record.getAmount(), BigDecimal::add);
        }

        List<Anomaly> anomalies = new ArrayList<>();
        for (Map.Entry<String, Map<LocalDate, BigDecimal>> storeEntry : dailyByStore.entrySet()) {
            String storeName = storeEntry.getKey();
            Map<LocalDate, BigDecimal> daily = storeEntry.getValue();
            for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
                BigDecimal daySales = Money.of(daily.getOrDefault(day, BigDecimal.ZERO));
                BigDecimal sumPrev = BigDecimal.ZERO;
                for (int i = 1; i <= 7; i++) {
                    sumPrev = sumPrev.add(daily.getOrDefault(day.minusDays(i), BigDecimal.ZERO));
                }
                BigDecimal avg = Money.divide(sumPrev, 7);
                if (avg.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                BigDecimal drop = avg.subtract(daySales);
                BigDecimal dropRatio = drop.divide(avg, 4, java.math.RoundingMode.HALF_UP);
                if (dropRatio.compareTo(DROP_THRESHOLD) >= 0) {
                    anomalies.add(new Anomaly(
                            storeName,
                            day.toString(),
                            daySales,
                            avg,
                            dropRatio,
                            "销售额 " + daySales.toPlainString() + " 元，近7日均值 "
                                    + avg.toPlainString() + " 元，下降 "
                                    + dropRatio.multiply(new BigDecimal("100")).setScale(1, java.math.RoundingMode.HALF_UP)
                                    + "%"
                    ));
                }
            }
        }
        anomalies.sort(Comparator.comparing(Anomaly::date).reversed().thenComparing(Anomaly::storeName));
        return anomalies;
    }

    public boolean isAnomaly(BigDecimal daySales, BigDecimal sevenDayAverage) {
        if (sevenDayAverage == null || sevenDayAverage.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        BigDecimal sales = daySales == null ? BigDecimal.ZERO : daySales;
        BigDecimal dropRatio = sevenDayAverage.subtract(sales)
                .divide(sevenDayAverage, 4, java.math.RoundingMode.HALF_UP);
        return dropRatio.compareTo(DROP_THRESHOLD) >= 0;
    }

    public BigDecimal keepRatio() {
        return KEEP_RATIO;
    }

    static void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("请选择开始日期和结束日期");
        }
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("结束日期不能早于开始日期");
        }
    }

    static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || "全部".equals(trimmed) || "全部门店".equals(trimmed) || "全部品类".equals(trimmed)) {
            return null;
        }
        return trimmed;
    }

    private static List<SalesRecord> filter(List<SalesRecord> records, String store, String category) {
        if (store == null && category == null) {
            return records;
        }
        List<SalesRecord> result = new ArrayList<>();
        for (SalesRecord record : records) {
            if (store != null && !store.equals(record.getStoreName())) {
                continue;
            }
            if (category != null && !category.equals(record.getCategory())) {
                continue;
            }
            result.add(record);
        }
        return result;
    }

    private static class StoreAgg {
        final String name;
        BigDecimal amount = BigDecimal.ZERO;
        long orders = 0;

        StoreAgg(String name) {
            this.name = name;
        }
    }

    private static class ProductAgg {
        final String productName;
        final String category;
        BigDecimal amount = BigDecimal.ZERO;
        BigDecimal quantity = BigDecimal.ZERO;
        long orders = 0;

        ProductAgg(String productName, String category) {
            this.productName = productName;
            this.category = category;
        }
    }

    public record StoreRank(String storeName, BigDecimal amount, long orderCount, BigDecimal avgOrderValue) {
    }

    public record CategoryShare(String category, BigDecimal amount, BigDecimal ratio) {
    }

    public record ProductRank(int rank, String productName, String category, BigDecimal amount,
                              BigDecimal quantity, long orderCount, BigDecimal ratio) {
    }

    public record DailyPoint(String date, BigDecimal amount) {
    }

    public record Anomaly(String storeName, String date, BigDecimal daySales, BigDecimal sevenDayAvg,
                          BigDecimal dropRatio, String message) {
    }

    public record FilterOptions(List<String> stores, List<String> categories) {
    }

    public record DashboardView(
            String from,
            String to,
            String store,
            String category,
            boolean hasData,
            BigDecimal salesAmount,
            long orderCount,
            BigDecimal avgOrderValue,
            List<StoreRank> storeRanking,
            List<CategoryShare> categoryShare,
            List<ProductRank> productRanking,
            List<DailyPoint> dailyTrend,
            List<Anomaly> anomalies
    ) {
    }
}
