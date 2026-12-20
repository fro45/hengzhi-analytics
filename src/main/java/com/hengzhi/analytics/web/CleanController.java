package com.hengzhi.analytics.web;

import com.hengzhi.analytics.domain.CleanRun;
import com.hengzhi.analytics.dto.ApiError;
import com.hengzhi.analytics.service.DataCleanService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/clean")
public class CleanController {

    private final DataCleanService dataCleanService;

    public CleanController(DataCleanService dataCleanService) {
        this.dataCleanService = dataCleanService;
    }

    @GetMapping("/latest")
    public ResponseEntity<?> latest() {
        CleanRun run = dataCleanService.latest();
        if (run == null) {
            return ResponseEntity.ok(new ApiError("尚未执行清洗"));
        }
        return ResponseEntity.ok(run);
    }

    @PostMapping("/run")
    public CleanRun run(Authentication authentication) {
        return dataCleanService.runClean(authentication.getName());
    }
}
