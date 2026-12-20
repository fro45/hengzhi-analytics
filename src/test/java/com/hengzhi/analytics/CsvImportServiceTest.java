package com.hengzhi.analytics;

import com.hengzhi.analytics.domain.ImportFailure;
import com.hengzhi.analytics.domain.ImportJob;
import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.repo.ImportFailureRepository;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import com.hengzhi.analytics.repo.StoreRepository;
import com.hengzhi.analytics.service.CsvImportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class CsvImportServiceTest {

    @Autowired
    private CsvImportService csvImportService;
    @Autowired
    private SalesRecordRepository salesRecordRepository;
    @Autowired
    private StoreRepository storeRepository;
    @Autowired
    private ImportFailureRepository importFailureRepository;

    @BeforeEach
    void setUp() {
        salesRecordRepository.deleteAll();
        importFailureRepository.deleteAll();
        if (storeRepository.findByName("上海南京东路店").isEmpty()) {
            Store store = new Store();
            store.setCode("SH-NJDL");
            store.setName("上海南京东路店");
            store.setCity("上海");
            store.setActive(true);
            storeRepository.save(store);
        }
    }

    @Test
    void validRowIsPersistedWithCorrectFields() {
        String csv = """
                订单号,门店,品类,商品,数量,单价,成交时间
                HZTEST0001,上海南京东路店,休闲食品,每日坚果,2,29.90,2026-12-01 10:15:30
                """;
        ImportJob job = csvImportService.importText("valid.csv", csv, "analyst");
        assertEquals(1, job.getSuccessRows());
        assertEquals(0, job.getSkipRows());
        assertEquals(0, job.getFailRows());

        SalesRecord record = salesRecordRepository.findByOrderNo("HZTEST0001").orElseThrow();
        assertEquals("上海南京东路店", record.getStoreName());
        assertEquals("SH-NJDL", record.getStoreCode());
        assertEquals("休闲食品", record.getCategory());
        assertEquals("每日坚果", record.getProductName());
        assertEquals(0, record.getQuantity().compareTo(new BigDecimal("2")));
        assertEquals(0, record.getUnitPrice().compareTo(new BigDecimal("29.90")));
        assertEquals(0, record.getAmount().compareTo(new BigDecimal("59.80")));
        assertEquals(LocalDateTime.of(2026, 12, 1, 10, 15, 30), record.getTradedAt());
    }

    @Test
    void duplicateOrderNoIsSkipped() {
        String csv = """
                订单号,门店,品类,商品,数量,单价,成交时间
                HZTEST0002,上海南京东路店,饮料冲调,茉莉绿茶,1,6.50,2026-12-02 09:00:00
                """;
        csvImportService.importText("first.csv", csv, "analyst");
        ImportJob second = csvImportService.importText("second.csv", csv, "analyst");
        assertEquals(0, second.getSuccessRows());
        assertEquals(1, second.getSkipRows());
        assertEquals(0, second.getFailRows());
        assertEquals(1, salesRecordRepository.count());
    }

    @Test
    void invalidRowsGoToFailureDetailsWithoutBlockingValidRows() {
        String csv = """
                订单号,门店,品类,商品,数量,单价,成交时间
                HZTEST0003,上海南京东路店,日用百货,原生木浆抽纸,1,15.90,2026-12-03 11:20:00
                HZTEST0004,上海南京东路店,日用百货,,1,15.90,2026-12-03 11:21:00
                HZTEST0005,上海南京东路店,日用百货,加厚垃圾袋,0,11.80,2026-12-03 11:22:00
                HZTEST0006,上海南京东路店,日用百货,软毛牙刷套装,1,-19.90,2026-12-03 11:23:00
                HZTEST0007,上海南京东路店,日用百货,深层洗衣液,1,32.50,不是日期
                HZTEST0008,上海南京东路店,饮料冲调,全脂纯牛奶,3,13.50,2026-12-03 18:05:00
                """;
        ImportJob job = csvImportService.importText("mixed.csv", csv, "analyst");
        assertEquals(2, job.getSuccessRows());
        assertEquals(0, job.getSkipRows());
        assertEquals(4, job.getFailRows());
        assertTrue(salesRecordRepository.findByOrderNo("HZTEST0003").isPresent());
        assertTrue(salesRecordRepository.findByOrderNo("HZTEST0008").isPresent());
        assertTrue(salesRecordRepository.findByOrderNo("HZTEST0004").isEmpty());

        List<ImportFailure> failures = importFailureRepository.findByJobIdOrderByLineNumberAsc(job.getId());
        assertEquals(4, failures.size());
        assertTrue(failures.stream().anyMatch(f -> f.getReason().contains("缺字段")));
        assertTrue(failures.stream().anyMatch(f -> f.getReason().contains("数量不是正数")));
        assertTrue(failures.stream().anyMatch(f -> f.getReason().contains("单价不是正数")));
        assertTrue(failures.stream().anyMatch(f -> f.getReason().contains("日期无法解析")));
    }
}
