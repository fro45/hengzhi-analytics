package com.hengzhi.analytics.web;

import com.hengzhi.analytics.domain.DailyReport;
import com.hengzhi.analytics.domain.ImportFailure;
import com.hengzhi.analytics.domain.ImportJob;
import com.hengzhi.analytics.dto.DailyReportRequest;
import com.hengzhi.analytics.repo.ImportFailureRepository;
import com.hengzhi.analytics.repo.ImportJobRepository;
import com.hengzhi.analytics.service.CsvImportService;
import com.hengzhi.analytics.service.DailyReportService;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/collect")
public class CollectController {

    private final CsvImportService csvImportService;
    private final DailyReportService dailyReportService;
    private final ImportJobRepository importJobRepository;
    private final ImportFailureRepository importFailureRepository;

    public CollectController(CsvImportService csvImportService,
                             DailyReportService dailyReportService,
                             ImportJobRepository importJobRepository,
                             ImportFailureRepository importFailureRepository) {
        this.csvImportService = csvImportService;
        this.dailyReportService = dailyReportService;
        this.importJobRepository = importJobRepository;
        this.importFailureRepository = importFailureRepository;
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> importCsv(@RequestParam("file") MultipartFile file, Authentication authentication)
            throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要上传的 CSV 文件");
        }
        String original = file.getOriginalFilename() == null ? "upload.csv" : file.getOriginalFilename();
        if (!original.toLowerCase().endsWith(".csv")) {
            throw new IllegalArgumentException("仅支持 CSV 文件");
        }
        ImportJob job = csvImportService.importCsv(original, file.getBytes(), authentication.getName());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("job", job);
        body.put("failures", importFailureRepository.findByJobIdOrderByLineNumberAsc(job.getId()));
        return body;
    }

    @GetMapping("/jobs")
    public List<ImportJob> jobs() {
        return importJobRepository.findAllByOrderByCreatedAtDescIdDesc();
    }

    @GetMapping("/jobs/{id}/failures")
    public List<ImportFailure> failures(@PathVariable Long id) {
        if (!importJobRepository.existsById(id)) {
            throw new IllegalArgumentException("采集任务不存在");
        }
        return importFailureRepository.findByJobIdOrderByLineNumberAsc(id);
    }

    @GetMapping("/daily-reports")
    public List<DailyReport> dailyReports() {
        return dailyReportService.listRecent();
    }

    @PostMapping("/daily-reports")
    public DailyReportService.SubmitResult submitDaily(@RequestBody DailyReportRequest request,
                                                       Authentication authentication) {
        return dailyReportService.submit(request, authentication.getName());
    }
}
