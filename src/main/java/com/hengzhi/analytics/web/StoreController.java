package com.hengzhi.analytics.web;

import com.hengzhi.analytics.domain.Store;
import com.hengzhi.analytics.dto.StoreRequest;
import com.hengzhi.analytics.service.StoreAdminService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class StoreController {

    private final StoreAdminService storeAdminService;

    public StoreController(StoreAdminService storeAdminService) {
        this.storeAdminService = storeAdminService;
    }

    @GetMapping("/stores")
    public List<Store> listActive() {
        return storeAdminService.listActive();
    }

    @GetMapping("/admin/stores")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Store> listAll() {
        return storeAdminService.listAll();
    }

    @PostMapping("/admin/stores")
    @PreAuthorize("hasRole('ADMIN')")
    public Store create(@RequestBody StoreRequest request) {
        return storeAdminService.create(request);
    }

    @PutMapping("/admin/stores/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Store update(@PathVariable Long id, @RequestBody StoreRequest request) {
        return storeAdminService.update(id, request);
    }
}
