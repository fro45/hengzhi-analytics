package com.hengzhi.analytics.service;

import com.hengzhi.analytics.domain.CleanRun;
import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.repo.CleanRunRepository;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import com.hengzhi.analytics.repo.StoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class DataCleanService {

    private final SalesRecordRepository salesRecordRepository;
    private final StoreRepository storeRepository;
    private final CleanRunRepository cleanRunRepository;

    public DataCleanService(SalesRecordRepository salesRecordRepository,
                            StoreRepository storeRepository,
                            CleanRunRepository cleanRunRepository) {
        this.salesRecordRepository = salesRecordRepository;
        this.storeRepository = storeRepository;
        this.cleanRunRepository = cleanRunRepository;
    }

    @Transactional
    public CleanRun runClean(String operator) {
        Map<String, Store> storesByName = new HashMap<>();
        for (Store store : storeRepository.findAll()) {
            storesByName.put(store.getName(), store);
        }

        List<SalesRecord> records = salesRecordRepository.findAll();
        int trimmed = 0;
        int amountFixed = 0;
        int storeBound = 0;
        int unknownStore = 0;

        for (SalesRecord record : records) {
            boolean dirty = false;
            String orderNo = trimToEmpty(record.getOrderNo());
            String storeName = trimToEmpty(record.getStoreName());
            String category = trimToEmpty(record.getCategory());
            String product = trimToEmpty(record.getProductName());
            if (!Objects.equals(orderNo, record.getOrderNo())
                    || !Objects.equals(storeName, record.getStoreName())
                    || !Objects.equals(category, record.getCategory())
                    || !Objects.equals(product, record.getProductName())) {
                record.setOrderNo(orderNo);
                record.setStoreName(storeName);
                record.setCategory(category);
                record.setProductName(product);
                trimmed++;
                dirty = true;
            }

            BigDecimal expected = Money.amount(record.getQuantity(), record.getUnitPrice());
            if (record.getAmount() == null || record.getAmount().compareTo(expected) != 0) {
                record.setAmount(expected);
                amountFixed++;
                dirty = true;
            } else if (record.getUnitPrice() != null && record.getUnitPrice().scale() != Money.SCALE) {
                record.setUnitPrice(Money.of(record.getUnitPrice()));
                dirty = true;
            }

            Store matched = storesByName.get(record.getStoreName());
            if (matched != null) {
                storeBound++;
                if (!Objects.equals(matched.getCode(), record.getStoreCode())) {
                    record.setStoreCode(matched.getCode());
                    dirty = true;
                }
            } else {
                unknownStore++;
                if (record.getStoreCode() != null) {
                    record.setStoreCode(null);
                    dirty = true;
                }
            }

            if (dirty) {
                salesRecordRepository.save(record);
            }
        }

        CleanRun run = new CleanRun();
        run.setRanAt(LocalDateTime.now());
        run.setOperator(operator == null || operator.isBlank() ? "系统" : operator);
        run.setScannedRows(records.size());
        run.setTrimmedRows(trimmed);
        run.setAmountFixedRows(amountFixed);
        run.setStoreBoundRows(storeBound);
        run.setUnknownStoreRows(unknownStore);
        run.setDetail(buildDetail(records.size(), trimmed, amountFixed, storeBound, unknownStore));
        return cleanRunRepository.save(run);
    }

    public CleanRun latest() {
        return cleanRunRepository.findFirstByOrderByRanAtDescIdDesc().orElse(null);
    }

    private String buildDetail(int scanned, int trimmed, int amountFixed, int storeBound, int unknownStore) {
        return "清洗规则：去除首尾空白；按数量×单价重算成交金额（保留两位小数）；"
                + "按门店名单匹配门店编码；未匹配门店记为待核对。"
                + "本次扫描 " + scanned + " 行，去空白 " + trimmed + " 行，重算金额 " + amountFixed
                + " 行，已匹配门店 " + storeBound + " 行，未匹配门店 " + unknownStore + " 行。";
    }

    private String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
