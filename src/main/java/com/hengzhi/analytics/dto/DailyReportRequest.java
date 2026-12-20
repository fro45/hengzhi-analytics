package com.hengzhi.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyReportRequest(
        Long storeId,
        LocalDate reportDate,
        BigDecimal turnover,
        Integer orderCount,
        String remark
) {
}
