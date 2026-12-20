package com.hengzhi.analytics.service;

import com.hengzhi.analytics.domain.SalesRecord;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ExportService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final byte[] UTF8_BOM = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private final AnalyticsService analyticsService;

    public ExportService(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    public byte[] exportSalesCsv(LocalDate from, LocalDate to) {
        return exportSalesCsv(from, to, null, null);
    }

    public byte[] exportSalesCsv(LocalDate from, LocalDate to, String store, String category) {
        List<SalesRecord> records = analyticsService.recordsInRange(from, to, store, category);
        StringBuilder sb = new StringBuilder();
        sb.append("订单号,门店,品类,商品,数量,单价,成交金额,成交时间\n");
        for (SalesRecord record : records) {
            sb.append(csv(record.getOrderNo())).append(',')
                    .append(csv(record.getStoreName())).append(',')
                    .append(csv(record.getCategory())).append(',')
                    .append(csv(record.getProductName())).append(',')
                    .append(record.getQuantity().toPlainString()).append(',')
                    .append(record.getUnitPrice().toPlainString()).append(',')
                    .append(record.getAmount().toPlainString()).append(',')
                    .append(record.getTradedAt().format(TIME_FORMAT))
                    .append('\n');
        }
        byte[] body = sb.toString().getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[UTF8_BOM.length + body.length];
        System.arraycopy(UTF8_BOM, 0, out, 0, UTF8_BOM.length);
        System.arraycopy(body, 0, out, UTF8_BOM.length, body.length);
        return out;
    }

    private String csv(String value) {
        if (value == null) {
            return "";
        }
        boolean quote = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return quote ? "\"" + escaped + "\"" : escaped;
    }
}
