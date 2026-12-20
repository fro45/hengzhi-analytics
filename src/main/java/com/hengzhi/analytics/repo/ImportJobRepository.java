package com.hengzhi.analytics.repo;

import com.hengzhi.analytics.domain.ImportJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImportJobRepository extends JpaRepository<ImportJob, Long> {
    List<ImportJob> findAllByOrderByCreatedAtDescIdDesc();
}
