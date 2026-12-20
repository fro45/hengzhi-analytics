package com.hengzhi.analytics;

import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import com.hengzhi.analytics.service.AnalyticsService;
import com.hengzhi.analytics.service.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class AnalyticsServiceTest {

    @Autowired
    private AnalyticsService analyticsService;
    @Autowired
    private SalesRecordRepository salesRecordRepository;

    @BeforeEach
    void setUp() {
        salesRecordRepository.deleteAll();
    }

    @Test
    void salesOrdersAndAverageOrderValueAreAggregated() {
        save("A1", "上海南京东路店", "休闲食品", "每日坚果", "2", "10.00", LocalDateTime.of(2026, 12, 10, 10, 0));
        save("A2", "上海南京东路店", "饮料冲调", "茉莉绿茶", "1", "20.00", LocalDateTime.of(2026, 12, 10, 11, 0));
        save("A3", "北京王府井店", "日用百货", "原生木浆抽纸", "1", "30.00", LocalDateTime.of(2026, 12, 11, 12, 0));
        save("A4", "北京王府井店", "日用百货", "原生木浆抽纸", "1", "99.00", LocalDateTime.of(2026, 12, 20, 12, 0));

        AnalyticsService.DashboardView view = analyticsService.dashboard(
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11));

        assertEquals(0, view.salesAmount().compareTo(new BigDecimal("70.00")));
        assertEquals(3, view.orderCount());
        assertEquals(0, view.avgOrderValue().compareTo(new BigDecimal("23.33")));
        assertEquals(2, view.storeRanking().size());
        assertEquals("上海南京东路店", view.storeRanking().get(0).storeName());
        assertEquals(0, view.storeRanking().get(0).amount().compareTo(new BigDecimal("40.00")));
        assertEquals("北京王府井店", view.storeRanking().get(1).storeName());
        assertEquals(0, view.storeRanking().get(1).amount().compareTo(new BigDecimal("30.00")));
        assertFalse(view.categoryShare().isEmpty());
        assertEquals(2, view.dailyTrend().size());
    }

    @Test
    void averageOrderValueHandlesZeroOrders() {
        AnalyticsService.DashboardView view = analyticsService.dashboard(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2));
        assertEquals(0, view.salesAmount().compareTo(BigDecimal.ZERO.setScale(2)));
        assertEquals(0, view.orderCount());
        assertEquals(0, view.avgOrderValue().compareTo(BigDecimal.ZERO.setScale(2)));
        assertEquals(0, Money.divide(new BigDecimal("10.00"), 0).compareTo(new BigDecimal("0.00")));
    }

    @Test
    void salesDropOverFortyPercentAgainstSevenDayAverageIsDetected() {
        LocalDate day = LocalDate.of(2026, 12, 15);
        for (int i = 1; i <= 7; i++) {
            save("P" + i, "成都春熙路店", "生鲜果蔬", "烟台红富士", "10", "10.00",
                    day.minusDays(i).atTime(10, 0));
        }
        save("DROP1", "成都春熙路店", "生鲜果蔬", "烟台红富士", "5", "10.00", day.atTime(10, 0));
        save("OK1", "上海南京东路店", "生鲜果蔬", "烟台红富士", "10", "10.00", day.atTime(11, 0));
        for (int i = 1; i <= 7; i++) {
            save("S" + i, "上海南京东路店", "生鲜果蔬", "烟台红富士", "10", "10.00",
                    day.minusDays(i).atTime(11, 0));
        }

        List<AnalyticsService.Anomaly> anomalies = analyticsService.detectAnomalies(day, day);
        assertEquals(1, anomalies.size());
        assertEquals("成都春熙路店", anomalies.get(0).storeName());
        assertEquals(day.toString(), anomalies.get(0).date());
        assertTrue(anomalies.get(0).dropRatio().compareTo(new BigDecimal("0.40")) >= 0);
        assertTrue(analyticsService.isAnomaly(new BigDecimal("50.00"), new BigDecimal("100.00")));
        assertFalse(analyticsService.isAnomaly(new BigDecimal("70.00"), new BigDecimal("100.00")));
    }

    private void save(String orderNo, String store, String category, String product,
                      String qty, String price, LocalDateTime tradedAt) {
        SalesRecord record = new SalesRecord();
        record.setOrderNo(orderNo);
        record.setStoreName(store);
        record.setCategory(category);
        record.setProductName(product);
        record.setQuantity(new BigDecimal(qty));
        record.setUnitPrice(new BigDecimal(price));
        record.setAmount(Money.amount(record.getQuantity(), record.getUnitPrice()));
        record.setTradedAt(tradedAt);
        record.setSource("TEST");
        salesRecordRepository.save(record);
    }
}
