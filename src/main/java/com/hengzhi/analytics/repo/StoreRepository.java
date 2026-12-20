package com.hengzhi.analytics.repo;

import com.hengzhi.analytics.domain.Store;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StoreRepository extends JpaRepository<Store, Long> {
    Optional<Store> findByName(String name);

    Optional<Store> findByCode(String code);

    List<Store> findAllByOrderByCodeAsc();

    List<Store> findByActiveTrueOrderByCodeAsc();

    boolean existsByCode(String code);

    boolean existsByName(String name);
}
