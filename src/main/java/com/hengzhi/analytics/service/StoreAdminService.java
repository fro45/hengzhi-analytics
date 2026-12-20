package com.hengzhi.analytics.service;

import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.dto.StoreRequest;
import com.hengzhi.analytics.repo.StoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StoreAdminService {

    private final StoreRepository storeRepository;

    public StoreAdminService(StoreRepository storeRepository) {
        this.storeRepository = storeRepository;
    }

    public List<Store> listAll() {
        return storeRepository.findAllByOrderByCodeAsc();
    }

    public List<Store> listActive() {
        return storeRepository.findByActiveTrueOrderByCodeAsc();
    }

    @Transactional
    public Store create(StoreRequest request) {
        validate(request, true);
        if (storeRepository.existsByCode(request.code().trim())) {
            throw new IllegalArgumentException("门店编码已存在");
        }
        if (storeRepository.existsByName(request.name().trim())) {
            throw new IllegalArgumentException("门店名称已存在");
        }
        Store store = new Store();
        store.setCode(request.code().trim());
        store.setName(request.name().trim());
        store.setCity(request.city().trim());
        store.setActive(request.active() == null || request.active());
        return storeRepository.save(store);
    }

    @Transactional
    public Store update(Long id, StoreRequest request) {
        Store store = storeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("门店不存在"));
        validate(request, false);
        if (request.code() != null && !request.code().isBlank()) {
            storeRepository.findByCode(request.code().trim()).ifPresent(other -> {
                if (!other.getId().equals(id)) {
                    throw new IllegalArgumentException("门店编码已存在");
                }
            });
            store.setCode(request.code().trim());
        }
        if (request.name() != null && !request.name().isBlank()) {
            storeRepository.findByName(request.name().trim()).ifPresent(other -> {
                if (!other.getId().equals(id)) {
                    throw new IllegalArgumentException("门店名称已存在");
                }
            });
            store.setName(request.name().trim());
        }
        if (request.city() != null && !request.city().isBlank()) {
            store.setCity(request.city().trim());
        }
        if (request.active() != null) {
            store.setActive(request.active());
        }
        return storeRepository.save(store);
    }

    private void validate(StoreRequest request, boolean creating) {
        if (request == null) {
            throw new IllegalArgumentException("门店信息不能为空");
        }
        if (creating) {
            if (isBlank(request.code()) || isBlank(request.name()) || isBlank(request.city())) {
                throw new IllegalArgumentException("门店编码、名称、城市均不能为空");
            }
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
