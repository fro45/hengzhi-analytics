package com.hengzhi.analytics;

import com.hengzhi.analytics.domain.CleanRun;
import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import com.hengzhi.analytics.repo.StoreRepository;
import com.hengzhi.analytics.service.DataCleanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest
class DataCleanServiceTest {

    @Autowired
    private DataCleanService dataCleanService;
    @Autowired
    private SalesRecordRepository salesRecordRepository;
    @Autowired
    private StoreRepository storeRepository;

    @BeforeEach
    void setUp() {
        salesRecordRepository.deleteAll();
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
    void matchedStoresAreCountedEvenWhenCodeAlreadyBound() {
        salesRecordRepository.save(record("CLEAN0001", " 上海南京东路店 ", "SH-NJDL"));
        salesRecordRepository.save(record("CLEAN0002", "未知门店", null));

        CleanRun first = dataCleanService.runClean("analyst");
        assertEquals(2, first.getScannedRows());
        assertEquals(1, first.getStoreBoundRows());
        assertEquals(1, first.getUnknownStoreRows());
        assertEquals(1, first.getTrimmedRows());
        assertEquals("SH-NJDL", salesRecordRepository.findByOrderNo("CLEAN0001").orElseThrow().getStoreCode());
        assertNull(salesRecordRepository.findByOrderNo("CLEAN0002").orElseThrow().getStoreCode());

        CleanRun second = dataCleanService.runClean("analyst");
        assertEquals(1, second.getStoreBoundRows());
        assertEquals(1, second.getUnknownStoreRows());
    }

    private SalesRecord record(String orderNo, String storeName, String storeCode) {
        SalesRecord record = new SalesRecord();
        record.setOrderNo(orderNo);
        record.setStoreName(storeName);
        record.setStoreCode(storeCode);
        record.setCategory("休闲食品");
        record.setProductName("每日坚果");
        record.setQuantity(new BigDecimal("1"));
        record.setUnitPrice(new BigDecimal("29.90"));
        record.setAmount(new BigDecimal("29.90"));
        record.setTradedAt(LocalDateTime.of(2026, 12, 8, 10, 0));
        record.setSource("测试");
        return record;
    }
}
