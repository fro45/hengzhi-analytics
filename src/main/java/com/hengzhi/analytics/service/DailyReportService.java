package com.hengzhi.analytics.service;

import com.hengzhi.analytics.domain.DailyReport;
import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.dto.DailyReportRequest;
import com.hengzhi.analytics.repo.DailyReportRepository;
import com.hengzhi.analytics.repo.StoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DailyReportService {

    private final DailyReportRepository dailyReportRepository;
    private final StoreRepository storeRepository;

    public DailyReportService(DailyReportRepository dailyReportRepository, StoreRepository storeRepository) {
        this.dailyReportRepository = dailyReportRepository;
        this.storeRepository = storeRepository;
    }

    public List<DailyReport> listRecent() {
        return dailyReportRepository.findAllByOrderByReportDateDescIdDesc();
    }

    @Transactional
    public SubmitResult submit(DailyReportRequest request, String operator) {
        if (request == null || request.storeId() == null || request.reportDate() == null) {
            throw new IllegalArgumentException("请选择门店和日期");
        }
        if (request.turnover() == null || request.turnover().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("营业额不能为空且不能为负数");
        }
        if (request.orderCount() == null || request.orderCount() < 0) {
            throw new IllegalArgumentException("订单数不能为空且不能为负数");
        }
        if (request.reportDate().isAfter(LocalDate.now().plusDays(1))) {
            throw new IllegalArgumentException("日报日期不能晚于明天");
        }

        Store store = storeRepository.findById(request.storeId())
                .orElseThrow(() -> new IllegalArgumentException("门店不存在"));
        if (!store.isActive()) {
            throw new IllegalArgumentException("该门店已停用，不能填报日报");
        }

        LocalDateTime now = LocalDateTime.now();
        DailyReport existing = dailyReportRepository
                .findByStoreIdAndReportDate(store.getId(), request.reportDate())
                .orElse(null);
        boolean updated = existing != null;
        DailyReport report = updated ? existing : new DailyReport();
        report.setStoreId(store.getId());
        report.setStoreName(store.getName());
        report.setReportDate(request.reportDate());
        report.setTurnover(Money.of(request.turnover()));
        report.setOrderCount(request.orderCount());
        report.setRemark(request.remark() == null ? "" : request.remark().trim());
        report.setSubmittedBy(operator);
        if (!updated) {
            report.setSubmittedAt(now);
        }
        report.setUpdatedAt(now);
        dailyReportRepository.save(report);
        String message = updated
                ? "该门店当日已有日报，已按本次填报更新营业额、订单数和备注。"
                : "日报已新建。";
        return new SubmitResult(report, updated, message);
    }

    public record SubmitResult(DailyReport report, boolean updated, String message) {
    }
}
