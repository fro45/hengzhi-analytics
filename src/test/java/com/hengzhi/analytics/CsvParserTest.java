package com.hengzhi.analytics;

import com.hengzhi.analytics.service.CsvParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvParserTest {

    @Test
    void parsesQuotedFieldsAndBom() {
        String csv = "\uFEFF订单号,门店,商品\nA1,\"上海,南京东路店\",每日坚果\n";
        List<String[]> rows = CsvParser.parse(csv);
        assertEquals(2, rows.size());
        assertEquals("订单号", rows.get(0)[0]);
        assertEquals("上海,南京东路店", rows.get(1)[1]);
        assertEquals("每日坚果", rows.get(1)[2]);
    }
}
