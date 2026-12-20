package com.hengzhi.analytics.repo;

import com.hengzhi.analytics.domain.DailyReport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyReportRepository extends JpaRepository<DailyReport, Long> {
    Optional<DailyReport> findByStoreIdAndReportDate(Long storeId, LocalDate reportDate);

    List<DailyReport> findAllByOrderByReportDateDescIdDesc();

    List<DailyReport> findByReportDateBetweenOrderByReportDateDesc(LocalDate from, LocalDate to);
}
