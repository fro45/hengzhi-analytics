package com.hengzhi.analytics;

import com.hengzhi.analytics.domain.DailyReport;
import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.domain.Role;
import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.domain.UserAccount;
import com.hengzhi.analytics.repo.DailyReportRepository;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import com.hengzhi.analytics.repo.StoreRepository;
import com.hengzhi.analytics.repo.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.hengzhi.analytics.service.AnalyticsService;
import com.hengzhi.analytics.service.ExportService;
import com.hengzhi.analytics.service.ReconcileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DashboardFilterAndReconcileTest {

    private static final LocalDate D10 = LocalDate.of(2026, 12, 10);
    private static final LocalDate D11 = LocalDate.of(2026, 12, 11);

    @Autowired
    private AnalyticsService analyticsService;
    @Autowired
    private ReconcileService reconcileService;
    @Autowired
    private ExportService exportService;
    @Autowired
    private SalesRecordRepository salesRecordRepository;
    @Autowired
    private DailyReportRepository dailyReportRepository;
    @Autowired
    private StoreRepository storeRepository;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserAccountRepository userAccountRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private Store shanghai;
    private Store beijing;

    @BeforeEach
    void setUp() {
        dailyReportRepository.deleteAll();
        salesRecordRepository.deleteAll();
        storeRepository.deleteAll();
        if (userAccountRepository.findByUsername("analyst").isEmpty()) {
            UserAccount account = new UserAccount();
            account.setUsername("analyst");
            account.setPasswordHash(passwordEncoder.encode("Analyst@2026"));
            account.setDisplayName("经营分析员");
            account.setRole(Role.ANALYST);
            userAccountRepository.save(account);
        }
        shanghai = store("SH-NJDL", "上海南京东路店", "上海");
        beijing = store("BJ-WFJ", "北京王府井店", "北京");

        save("A1", "上海南京东路店", "休闲食品", "每日坚果", "2", "10.00", D10.atTime(10, 0));
        save("A2", "上海南京东路店", "饮料冲调", "茉莉绿茶", "1", "20.00", D10.atTime(11, 0));
        save("A3", "北京王府井店", "日用百货", "原生木浆抽纸", "1", "30.00", D11.atTime(12, 0));
        save("A4", "北京王府井店", "休闲食品", "每日坚果", "1", "29.90", D11.atTime(13, 0));
        save("A5", "北京王府井店", "日用百货", "原生木浆抽纸", "1", "99.00", LocalDate.of(2026, 12, 20).atTime(12, 0));
    }

    @Test
    void dashboardFiltersByStoreAndCategoryTogetherWithDates() {
        AnalyticsService.DashboardView all = analyticsService.dashboard(D10, D11);
        assertEquals(0, all.salesAmount().compareTo(new BigDecimal("99.90")));
        assertEquals(4, all.orderCount());
        assertTrue(all.hasData());

        AnalyticsService.DashboardView byStore = analyticsService.dashboard(D10, D11, "北京王府井店", null);
        assertEquals(0, byStore.salesAmount().compareTo(new BigDecimal("59.90")));
        assertEquals(2, byStore.orderCount());
        assertEquals(1, byStore.storeRanking().size());
        assertEquals("北京王府井店", byStore.store());

        AnalyticsService.DashboardView byCategory = analyticsService.dashboard(D10, D11, "", "休闲食品");
        assertEquals(0, byCategory.salesAmount().compareTo(new BigDecimal("49.90")));
        assertEquals(2, byCategory.orderCount());
        assertEquals(1, byCategory.categoryShare().size());

        AnalyticsService.DashboardView both = analyticsService.dashboard(D10, D11, "上海南京东路店", "休闲食品");
        assertEquals(0, both.salesAmount().compareTo(new BigDecimal("20.00")));
        assertEquals(1, both.orderCount());
        assertEquals(1, both.productRanking().size());
        assertEquals("每日坚果", both.productRanking().get(0).productName());
    }

    @Test
    void filterWithoutMatchingDataReturnsEmptyViewInsteadOfError() {
        AnalyticsService.DashboardView none = analyticsService.dashboard(D10, D11, "上海南京东路店", "日用百货");
        assertFalse(none.hasData());
        assertEquals(0, none.orderCount());
        assertEquals(0, none.salesAmount().compareTo(new BigDecimal("0.00")));
        assertEquals(0, none.avgOrderValue().compareTo(new BigDecimal("0.00")));
        assertTrue(none.storeRanking().isEmpty());
        assertTrue(none.productRanking().isEmpty());
        assertEquals(2, none.dailyTrend().size());

        AnalyticsService.DashboardView unknownStore = analyticsService.dashboard(D10, D11, "不存在的门店", null);
        assertFalse(unknownStore.hasData());
    }

    @Test
    void productRankingIsOrderedByAmountAndFollowsFilters() {
        List<AnalyticsService.ProductRank> ranking = analyticsService.dashboard(D10, D11).productRanking();
        assertEquals(3, ranking.size());
        assertEquals("每日坚果", ranking.get(0).productName());
        assertEquals(0, ranking.get(0).amount().compareTo(new BigDecimal("49.90")));
        assertEquals(0, ranking.get(0).quantity().compareTo(new BigDecimal("3")));
        assertEquals(2, ranking.get(0).orderCount());
        assertEquals(1, ranking.get(0).rank());
        assertEquals("原生木浆抽纸", ranking.get(1).productName());
        assertEquals("茉莉绿茶", ranking.get(2).productName());

        List<AnalyticsService.ProductRank> shanghaiOnly =
                analyticsService.dashboard(D10, D11, "上海南京东路店", null).productRanking();
        assertEquals(2, shanghaiOnly.size());
        assertEquals("每日坚果", shanghaiOnly.get(0).productName());
        assertEquals(0, shanghaiOnly.get(0).amount().compareTo(new BigDecimal("20.00")));
    }

    @Test
    void exportFollowsStoreAndCategoryFilters() {
        String csv = new String(exportService.exportSalesCsv(D10, D11, "北京王府井店", "休闲食品"), StandardCharsets.UTF_8);
        assertTrue(csv.contains("A4"));
        assertFalse(csv.contains("A1"));
        assertFalse(csv.contains("A3"));
        assertFalse(csv.contains("A5"));
        assertEquals(2, csv.strip().split("\n").length);

        String empty = new String(exportService.exportSalesCsv(D10, D11, "上海南京东路店", "日用百货"), StandardCharsets.UTF_8);
        assertEquals(1, empty.strip().split("\n").length);
    }

    @Test
    void reconcileComparesDailyReportsWithSalesByStoreAndDay() {
        report(shanghai, D10, "40.00", 2);   // 明细 40.00 / 2 笔 -> 一致
        report(beijing, D10, "50.00", 3);    // 明细无 -> 无销售明细
        report(beijing, D11, "70.00", 1);    // 明细 59.90 / 2 笔 -> 有差额
        // 上海 D11 没有销售也没有日报，不应出现

        ReconcileService.ReconcileView view = reconcileService.reconcile(D10, D11, null, false);
        assertTrue(view.hasData());
        Map<String, ReconcileService.ReconcileRow> rows = view.rows().stream()
                .collect(Collectors.toMap(r -> r.storeName() + r.date(), Function.identity()));
        assertEquals(3, rows.size());

        ReconcileService.ReconcileRow sh10 = rows.get("上海南京东路店" + D10);
        assertEquals(ReconcileService.MATCHED, sh10.status());
        assertEquals(0, sh10.turnoverDiff().compareTo(BigDecimal.ZERO));

        ReconcileService.ReconcileRow bj11 = rows.get("北京王府井店" + D11);
        assertEquals(ReconcileService.MISMATCH, bj11.status());
        assertEquals(0, bj11.salesAmount().compareTo(new BigDecimal("59.90")));
        assertEquals(0, bj11.turnoverDiff().compareTo(new BigDecimal("10.10")));
        assertEquals(-1L, bj11.orderDiff());

        ReconcileService.ReconcileRow bj10 = rows.get("北京王府井店" + D10);
        assertEquals(ReconcileService.NO_SALES, bj10.status());

        assertNull(rows.get("上海南京东路店" + D11));

        ReconcileService.ReconcileView onlyBad = reconcileService.reconcile(D10, D11, null, true);
        assertEquals(2, onlyBad.rows().size());
        assertTrue(onlyBad.rows().stream().noneMatch(r -> ReconcileService.MATCHED.equals(r.status())));

        ReconcileService.ReconcileView shanghaiOnly = reconcileService.reconcile(D10, D11, "上海南京东路店", false);
        assertEquals(1, shanghaiOnly.rows().size());
        assertEquals(1, shanghaiOnly.summary().matchedRows());
    }

    @Test
    void reconcileMarksDaysWithSalesButNoReport() {
        ReconcileService.ReconcileView view = reconcileService.reconcile(D10, D10, null, false);
        assertEquals(1, view.rows().size());
        ReconcileService.ReconcileRow row = view.rows().get(0);
        assertEquals(ReconcileService.NO_REPORT, row.status());
        assertFalse(row.hasReport());
        assertNull(row.turnoverDiff());
        assertEquals(0, row.salesAmount().compareTo(new BigDecimal("40.00")));
    }

    @Test
    void reconcileWithoutDataReturnsEmptyView() {
        ReconcileService.ReconcileView view = reconcileService.reconcile(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 5), null, false);
        assertFalse(view.hasData());
        assertTrue(view.rows().isEmpty());
        assertEquals(0, view.summary().totalRows());
    }

    @Test
    void newApisRequireLoginAndWorkForAnalyst() throws Exception {
        mockMvc.perform(get("/api/analytics/reconcile").param("from", "2026-12-10").param("to", "2026-12-11"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/analytics/filters")).andExpect(status().isUnauthorized());

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content("{\"username\":\"analyst\",\"password\":\"Analyst@2026\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(get("/api/analytics/dashboard").session(session)
                        .param("from", "2026-12-10").param("to", "2026-12-11")
                        .param("store", "北京王府井店").param("category", "休闲食品"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderCount").value(1))
                .andExpect(jsonPath("$.productRanking[0].productName").value("每日坚果"));
        mockMvc.perform(get("/api/analytics/filters").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stores.length()").value(2))
                .andExpect(jsonPath("$.categories.length()").value(3));
        mockMvc.perform(get("/api/analytics/reconcile").session(session)
                        .param("from", "2026-12-10").param("to", "2026-12-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasData").value(true));
        mockMvc.perform(get("/api/analytics/reconcile").session(session)
                        .param("from", "2026-01-01").param("to", "2026-01-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasData").value(false));
    }

    private Store store(String code, String name, String city) {
        Store store = new Store();
        store.setCode(code);
        store.setName(name);
        store.setCity(city);
        store.setActive(true);
        return storeRepository.save(store);
    }

    private void report(Store store, LocalDate date, String turnover, int orders) {
        DailyReport report = new DailyReport();
        report.setStoreId(store.getId());
        report.setStoreName(store.getName());
        report.setReportDate(date);
        report.setTurnover(new BigDecimal(turnover));
        report.setOrderCount(orders);
        report.setRemark("");
        report.setSubmittedBy("analyst");
        report.setSubmittedAt(LocalDateTime.now());
        report.setUpdatedAt(LocalDateTime.now());
        dailyReportRepository.save(report);
    }

    private void save(String orderNo, String store, String category, String product,
                      String quantity, String price, LocalDateTime tradedAt) {
        SalesRecord record = new SalesRecord();
        record.setOrderNo(orderNo);
        record.setStoreName(store);
        record.setCategory(category);
        record.setProductName(product);
        record.setQuantity(new BigDecimal(quantity));
        record.setUnitPrice(new BigDecimal(price));
        record.setAmount(new BigDecimal(quantity).multiply(new BigDecimal(price)));
        record.setTradedAt(tradedAt);
        record.setSource("TEST");
        salesRecordRepository.save(record);
    }
}
