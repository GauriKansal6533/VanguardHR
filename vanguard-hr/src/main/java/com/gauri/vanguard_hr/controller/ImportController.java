package com.gauri.vanguard_hr.controller;

import com.gauri.vanguard_hr.dto.ImportBatchDTO;
import com.gauri.vanguard_hr.service.ImportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/imports")
public class ImportController {

    private final ImportService importService;

    public ImportController(ImportService importService) {
        this.importService = importService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ImportBatchDTO start(@RequestParam("jobProfileId") Long jobProfileId,
                                @RequestParam("files") List<MultipartFile> files) {
        return importService.startImport(jobProfileId, files);
    }

    @GetMapping("/{id}")
    public ImportBatchDTO get(@PathVariable Long id) {
        return importService.get(id);
    }

    @GetMapping
    public List<ImportBatchDTO> recent() {
        return importService.recent();
    }
}