package com.hengzhi.analytics.repo;

import com.hengzhi.analytics.domain.CleanRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CleanRunRepository extends JpaRepository<CleanRun, Long> {
    Optional<CleanRun> findFirstByOrderByRanAtDescIdDesc();
}
