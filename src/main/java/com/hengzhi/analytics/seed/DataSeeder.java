package com.hengzhi.analytics.seed;

import com.hengzhi.analytics.domain.DailyReport;
import com.hengzhi.analytics.domain.ImportFailure;
import com.hengzhi.analytics.domain.ImportJob;
import com.hengzhi.analytics.domain.Role;
import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.domain.UserAccount;
import com.hengzhi.analytics.repo.DailyReportRepository;
import com.hengzhi.analytics.repo.ImportFailureRepository;
import com.hengzhi.analytics.repo.ImportJobRepository;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import com.hengzhi.analytics.repo.StoreRepository;
import com.hengzhi.analytics.repo.UserAccountRepository;
import com.hengzhi.analytics.service.DataCleanService;
import com.hengzhi.analytics.service.Money;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Component
@ConditionalOnProperty(name = "hengzhi.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements ApplicationRunner {

    private static final String[][] STORES = {
            {"SH-NJDL", "上海南京东路店", "上海"},
            {"BJ-WFJ", "北京王府井店", "北京"},
            {"GZ-THC", "广州天河城店", "广州"},
            {"CD-CXL", "成都春熙路店", "成都"},
            {"HZ-HB", "杭州湖滨银泰店", "杭州"}
    };

    private static final String[][] PRODUCTS = {
            {"生鲜果蔬", "阳光玫瑰葡萄", "18.80"},
            {"生鲜果蔬", "烟台红富士", "9.90"},
            {"生鲜果蔬", "本地小白菜", "4.50"},
            {"生鲜果蔬", "鲜鸡蛋30枚", "22.80"},
            {"休闲食品", "海苔卷", "12.50"},
            {"休闲食品", "每日坚果", "29.90"},
            {"休闲食品", "苏打饼干", "8.80"},
            {"休闲食品", "手撕牛肉干", "36.00"},
            {"日用百货", "原生木浆抽纸", "15.90"},
            {"日用百货", "深层洗衣液", "32.50"},
            {"日用百货", "软毛牙刷套装", "19.90"},
            {"日用百货", "加厚垃圾袋", "11.80"},
            {"饮料冲调", "全脂纯牛奶", "13.50"},
            {"饮料冲调", "原味豆浆粉", "16.80"},
            {"饮料冲调", "茉莉绿茶", "6.50"},
            {"饮料冲调", "鲜榨橙汁", "9.90"}
    };

    private final UserAccountRepository userAccountRepository;
    private final StoreRepository storeRepository;
    private final SalesRecordRepository salesRecordRepository;
    private final DailyReportRepository dailyReportRepository;
    private final ImportJobRepository importJobRepository;
    private final ImportFailureRepository importFailureRepository;
    private final PasswordEncoder passwordEncoder;
    private final DataCleanService dataCleanService;

    public DataSeeder(UserAccountRepository userAccountRepository,
                      StoreRepository storeRepository,
                      SalesRecordRepository salesRecordRepository,
                      DailyReportRepository dailyReportRepository,
                      ImportJobRepository importJobRepository,
                      ImportFailureRepository importFailureRepository,
                      PasswordEncoder passwordEncoder,
                      DataCleanService dataCleanService) {
        this.userAccountRepository = userAccountRepository;
        this.storeRepository = storeRepository;
        this.salesRecordRepository = salesRecordRepository;
        this.dailyReportRepository = dailyReportRepository;
        this.importJobRepository = importJobRepository;
        this.importFailureRepository = importFailureRepository;
        this.passwordEncoder = passwordEncoder;
        this.dataCleanService = dataCleanService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userAccountRepository.count() > 0 || salesRecordRepository.count() > 0) {
            return;
        }
        seedUsers();
        List<Store> stores = seedStores();
        seedSales(stores);
        seedDailyReports(stores);
        seedHistoricalJob();
        dataCleanService.runClean("系统初始化");
    }

    private void seedUsers() {
        userAccountRepository.save(user("analyst", "Analyst@2026", "经营分析员", Role.ANALYST));
        userAccountRepository.save(user("admin", "Admin@2026", "系统管理员", Role.ADMIN));
    }

    private UserAccount user(String username, String rawPassword, String displayName, Role role) {
        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.setDisplayName(displayName);
        account.setRole(role);
        return account;
    }

    private List<Store> seedStores() {
        List<Store> stores = new ArrayList<>();
        for (String[] row : STORES) {
            Store store = new Store();
            store.setCode(row[0]);
            store.setName(row[1]);
            store.setCity(row[2]);
            store.setActive(true);
            stores.add(storeRepository.save(store));
        }
        return stores;
    }

    private void seedSales(List<Store> stores) {
        Random random = new Random(20261220L);
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(59);
        int seq = 1;
        List<SalesRecord> batch = new ArrayList<>();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            boolean weekend = day.getDayOfWeek().getValue() >= 6;
            for (int s = 0; s < stores.size(); s++) {
                Store store = stores.get(s);
                int base = 9 + s;
                if (weekend) {
                    base += 4;
                }
                int orders = base + random.nextInt(4);
                boolean chengduDip = "成都春熙路店".equals(store.getName()) && day.equals(end.minusDays(1));
                if (chengduDip) {
                    orders = 3;
                }
                for (int i = 0; i < orders; i++) {
                    String[] product = PRODUCTS[random.nextInt(PRODUCTS.length)];
                    BigDecimal quantity = BigDecimal.valueOf(1 + random.nextInt(chengduDip ? 2 : 4));
                    BigDecimal unitPrice = new BigDecimal(product[2]);
                    if (chengduDip) {
                        quantity = BigDecimal.ONE;
                    }
                    LocalTime time = LocalTime.of(8 + random.nextInt(13), random.nextInt(60), random.nextInt(60));
                    SalesRecord record = new SalesRecord();
                    record.setOrderNo(String.format("HZ%s%04d", day.toString().replace("-", ""), seq++));
                    record.setStoreName(store.getName());
                    record.setStoreCode(store.getCode());
                    record.setCategory(product[0]);
                    record.setProductName(product[1]);
                    record.setQuantity(quantity);
                    record.setUnitPrice(unitPrice);
                    record.setAmount(Money.amount(quantity, unitPrice));
                    record.setTradedAt(LocalDateTime.of(day, time));
                    record.setSource("SEED");
                    batch.add(record);
                    if (batch.size() >= 200) {
                        salesRecordRepository.saveAll(batch);
                        batch.clear();
                    }
                }
            }
        }
        if (!batch.isEmpty()) {
            salesRecordRepository.saveAll(batch);
        }
    }

    private void seedDailyReports(List<Store> stores) {
        LocalDate today = LocalDate.now();
        saveReport(stores.get(0), today.minusDays(1), "18642.50", 126, "周末客流平稳，晚高峰补货及时。", "analyst");
        saveReport(stores.get(1), today.minusDays(1), "16208.00", 118, "午市团购订单较多。", "analyst");
        saveReport(stores.get(2), today.minusDays(2), "14990.80", 109, "冷柜例行除霜，下午恢复正常。", "analyst");
        saveReport(stores.get(3), today.minusDays(1), "6120.40", 41, "周边道路施工，到店客流下降。", "analyst");
        saveReport(stores.get(4), today.minusDays(1), "17115.20", 121, "会员日活动带动饮料冲调。", "analyst");
    }

    private void saveReport(Store store, LocalDate date, String turnover, int orders, String remark, String user) {
        DailyReport report = new DailyReport();
        report.setStoreId(store.getId());
        report.setStoreName(store.getName());
        report.setReportDate(date);
        report.setTurnover(new BigDecimal(turnover));
        report.setOrderCount(orders);
        report.setRemark(remark);
        report.setSubmittedBy(user);
        LocalDateTime ts = date.plusDays(1).atTime(9, 10);
        report.setSubmittedAt(ts);
        report.setUpdatedAt(ts);
        dailyReportRepository.save(report);
    }

    private void seedHistoricalJob() {
        ImportJob job = new ImportJob();
        job.setFileName("历史销售明细-2026Q3补录.csv");
        job.setSuccessRows(48);
        job.setSkipRows(3);
        job.setFailRows(2);
        job.setOperator("analyst");
        job.setCreatedAt(LocalDateTime.now().minusDays(12).withHour(10).withMinute(24).withSecond(0).withNano(0));
        job.setSummary("成功 48 行，跳过重复 3 行，失败 2 行");
        job = importJobRepository.save(job);

        ImportFailure f1 = new ImportFailure();
        f1.setJobId(job.getId());
        f1.setLineNumber(17);
        f1.setRawContent("HZ202609180017,上海南京东路店,休闲食品,每日坚果,-2,29.90,2026-09-18 14:22:10");
        f1.setReason("数量不是正数");
        importFailureRepository.save(f1);

        ImportFailure f2 = new ImportFailure();
        f2.setJobId(job.getId());
        f2.setLineNumber(33);
        f2.setRawContent("HZ202609180033,杭州湖滨银泰店,饮料冲调,茉莉绿茶,2,6.50,2026/13/40");
        f2.setReason("日期无法解析");
        importFailureRepository.save(f2);
    }
}
