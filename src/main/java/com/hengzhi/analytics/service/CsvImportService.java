package com.hengzhi.analytics.service;

import com.hengzhi.analytics.domain.ImportFailure;
import com.hengzhi.analytics.domain.ImportJob;
import com.hengzhi.analytics.domain.SalesRecord;
import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.repo.ImportFailureRepository;
import com.hengzhi.analytics.repo.ImportJobRepository;
import com.hengzhi.analytics.repo.SalesRecordRepository;
import com.hengzhi.analytics.repo.StoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class CsvImportService {

    public static final String[] REQUIRED_HEADERS = {
            "订单号", "门店", "品类", "商品", "数量", "单价", "成交时间"
    };

    private static final DateTimeFormatter[] DATE_TIME_FORMATS = {
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-M-d H:m:s"),
            DateTimeFormatter.ofPattern("yyyy-M-d H:m")
    };

    private static final DateTimeFormatter[] DATE_FORMATS = {
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd"),
            DateTimeFormatter.ofPattern("yyyy-M-d")
    };

    private final SalesRecordRepository salesRecordRepository;
    private final StoreRepository storeRepository;
    private final ImportJobRepository importJobRepository;
    private final ImportFailureRepository importFailureRepository;
    private final DataCleanService dataCleanService;

    public CsvImportService(SalesRecordRepository salesRecordRepository,
                            StoreRepository storeRepository,
                            ImportJobRepository importJobRepository,
                            ImportFailureRepository importFailureRepository,
                            DataCleanService dataCleanService) {
        this.salesRecordRepository = salesRecordRepository;
        this.storeRepository = storeRepository;
        this.importJobRepository = importJobRepository;
        this.importFailureRepository = importFailureRepository;
        this.dataCleanService = dataCleanService;
    }

    @Transactional
    public ImportJob importCsv(String fileName, byte[] bytes, String operator) {
        String content = decodeUtf8(bytes);
        return importText(fileName, content, operator);
    }

    @Transactional
    public ImportJob importText(String fileName, String content, String operator) {
        List<String[]> rows = CsvParser.parse(content);
        ImportJob job = new ImportJob();
        job.setFileName(fileName == null || fileName.isBlank() ? "未命名.csv" : fileName);
        job.setOperator(operator);
        job.setCreatedAt(LocalDateTime.now());
        job.setSuccessRows(0);
        job.setSkipRows(0);
        job.setFailRows(0);

        if (rows.isEmpty() || CsvParser.isBlankRow(rows.get(0))) {
            job.setFailRows(1);
            job.setSummary("文件为空或缺少表头");
            job = importJobRepository.save(job);
            saveFailure(job.getId(), 1, "", "文件为空或缺少表头");
            return job;
        }

        Map<String, Integer> headerIndex = indexHeaders(rows.get(0));
        List<String> missing = new ArrayList<>();
        for (String required : REQUIRED_HEADERS) {
            if (!headerIndex.containsKey(required)) {
                missing.add(required);
            }
        }
        if (!missing.isEmpty()) {
            job.setFailRows(1);
            job.setSummary("表头缺少列：" + String.join("、", missing));
            job = importJobRepository.save(job);
            saveFailure(job.getId(), 1, String.join(",", rows.get(0)), job.getSummary());
            return job;
        }

        job = importJobRepository.save(job);

        Map<String, Store> storesByName = new HashMap<>();
        for (Store store : storeRepository.findAll()) {
            storesByName.put(store.getName(), store);
        }

        Set<String> seenInFile = new HashSet<>();
        int success = 0;
        int skip = 0;
        int fail = 0;

        for (int i = 1; i < rows.size(); i++) {
            String[] row = rows.get(i);
            int lineNumber = i + 1;
            if (CsvParser.isBlankRow(row)) {
                continue;
            }
            String raw = joinRaw(row);
            ParsedRow parsed = parseRow(row, headerIndex);
            if (parsed.error != null) {
                fail++;
                saveFailure(job.getId(), lineNumber, raw, parsed.error);
                continue;
            }
            if (!seenInFile.add(parsed.orderNo) || salesRecordRepository.existsByOrderNo(parsed.orderNo)) {
                skip++;
                continue;
            }
            SalesRecord record = new SalesRecord();
            record.setOrderNo(parsed.orderNo);
            record.setStoreName(parsed.storeName);
            Store matched = storesByName.get(parsed.storeName);
            if (matched != null) {
                record.setStoreCode(matched.getCode());
            }
            record.setCategory(parsed.category);
            record.setProductName(parsed.productName);
            record.setQuantity(parsed.quantity);
            record.setUnitPrice(parsed.unitPrice);
            record.setAmount(Money.amount(parsed.quantity, parsed.unitPrice));
            record.setTradedAt(parsed.tradedAt);
            record.setSource("IMPORT");
            salesRecordRepository.save(record);
            success++;
        }

        job.setSuccessRows(success);
        job.setSkipRows(skip);
        job.setFailRows(fail);
        job.setSummary("成功 " + success + " 行，跳过重复 " + skip + " 行，失败 " + fail + " 行");
        importJobRepository.save(job);

        dataCleanService.runClean(operator);
        return job;
    }

    public static String decodeUtf8(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return "";
        }
        Charset charset = StandardCharsets.UTF_8;
        String text = new String(bytes, charset);
        return CsvParser.stripBom(text);
    }

    private ParsedRow parseRow(String[] row, Map<String, Integer> headerIndex) {
        ParsedRow parsed = new ParsedRow();
        String orderNo = cell(row, headerIndex.get("订单号"));
        String storeName = cell(row, headerIndex.get("门店"));
        String category = cell(row, headerIndex.get("品类"));
        String product = cell(row, headerIndex.get("商品"));
        String quantityText = cell(row, headerIndex.get("数量"));
        String priceText = cell(row, headerIndex.get("单价"));
        String timeText = cell(row, headerIndex.get("成交时间"));

        List<String> missing = new ArrayList<>();
        if (orderNo.isEmpty()) missing.add("订单号");
        if (storeName.isEmpty()) missing.add("门店");
        if (category.isEmpty()) missing.add("品类");
        if (product.isEmpty()) missing.add("商品");
        if (quantityText.isEmpty()) missing.add("数量");
        if (priceText.isEmpty()) missing.add("单价");
        if (timeText.isEmpty()) missing.add("成交时间");
        if (!missing.isEmpty()) {
            parsed.error = "缺字段：" + String.join("、", missing);
            return parsed;
        }

        BigDecimal quantity = parsePositiveDecimal(quantityText);
        if (quantity == null) {
            parsed.error = "数量不是正数";
            return parsed;
        }
        BigDecimal price = parsePositiveDecimal(priceText);
        if (price == null) {
            parsed.error = "单价不是正数";
            return parsed;
        }
        LocalDateTime tradedAt = parseDateTime(timeText);
        if (tradedAt == null) {
            parsed.error = "日期无法解析";
            return parsed;
        }

        parsed.orderNo = orderNo;
        parsed.storeName = storeName;
        parsed.category = category;
        parsed.productName = product;
        parsed.quantity = quantity;
        parsed.unitPrice = Money.of(price);
        parsed.tradedAt = tradedAt;
        return parsed;
    }

    private Map<String, Integer> indexHeaders(String[] header) {
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int i = 0; i < header.length; i++) {
            String name = header[i] == null ? "" : header[i].trim();
            if (!name.isEmpty() && !index.containsKey(name)) {
                index.put(name, i);
            }
        }
        return index;
    }

    private String cell(String[] row, Integer idx) {
        if (idx == null || idx < 0 || idx >= row.length || row[idx] == null) {
            return "";
        }
        return row[idx].trim();
    }

    private BigDecimal parsePositiveDecimal(String text) {
        try {
            BigDecimal value = new BigDecimal(text.trim());
            if (value.compareTo(BigDecimal.ZERO) <= 0) {
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public static LocalDateTime parseDateTime(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim();
        if (value.isEmpty()) {
            return null;
        }
        for (DateTimeFormatter formatter : DATE_TIME_FORMATS) {
            try {
                return LocalDateTime.parse(value, formatter);
            } catch (DateTimeParseException ignored) {
                // try next
            }
        }
        for (DateTimeFormatter formatter : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, formatter).atStartOfDay();
            } catch (DateTimeParseException ignored) {
                // try next
            }
        }
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private void saveFailure(Long jobId, int lineNumber, String raw, String reason) {
        ImportFailure failure = new ImportFailure();
        failure.setJobId(jobId);
        failure.setLineNumber(lineNumber);
        failure.setRawContent(raw == null ? "" : raw);
        failure.setReason(reason);
        importFailureRepository.save(failure);
    }

    private String joinRaw(String[] row) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < row.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(row[i] == null ? "" : row[i]);
        }
        return sb.toString();
    }

    private static class ParsedRow {
        String orderNo;
        String storeName;
        String category;
        String productName;
        BigDecimal quantity;
        BigDecimal unitPrice;
        LocalDateTime tradedAt;
        String error;
    }
}
