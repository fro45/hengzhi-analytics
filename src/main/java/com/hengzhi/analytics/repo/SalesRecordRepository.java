package com.hengzhi.analytics.repo;

import com.hengzhi.analytics.domain.SalesRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SalesRecordRepository extends JpaRepository<SalesRecord, Long> {
    boolean existsByOrderNo(String orderNo);

    Optional<SalesRecord> findByOrderNo(String orderNo);

    List<SalesRecord> findByTradedAtGreaterThanEqualAndTradedAtLessThanOrderByTradedAtAsc(
            LocalDateTime from, LocalDateTime toExclusive);

    @Query("select s from SalesRecord s where s.tradedAt >= :from and s.tradedAt < :toExclusive order by s.tradedAt asc, s.orderNo asc")
    List<SalesRecord> findInRange(@Param("from") LocalDateTime from, @Param("toExclusive") LocalDateTime toExclusive);

    @Query("select distinct s.storeName from SalesRecord s order by s.storeName")
    List<String> findDistinctStoreNames();

    @Query("select distinct s.category from SalesRecord s order by s.category")
    List<String> findDistinctCategories();

    long countByStoreName(String storeName);
}
