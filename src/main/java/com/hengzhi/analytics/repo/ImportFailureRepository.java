package com.hengzhi.analytics.repo;

import com.hengzhi.analytics.domain.ImportFailure;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImportFailureRepository extends JpaRepository<ImportFailure, Long> {
    List<ImportFailure> findByJobIdOrderByLineNumberAsc(Long jobId);
}
