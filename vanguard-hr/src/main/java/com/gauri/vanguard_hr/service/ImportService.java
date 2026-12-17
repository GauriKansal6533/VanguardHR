package com.gauri.vanguard_hr.service;

import com.gauri.vanguard_hr.dto.ImportBatchDTO;
import com.gauri.vanguard_hr.dto.ImportItemDTO;
import com.gauri.vanguard_hr.exception.BadRequestException;
import com.gauri.vanguard_hr.exception.NotFoundException;
import com.gauri.vanguard_hr.model.ImportBatch;
import com.gauri.vanguard_hr.model.ImportItem;
import com.gauri.vanguard_hr.model.ImportItemStage;
import com.gauri.vanguard_hr.model.JobProfile;
import com.gauri.vanguard_hr.repository.ImportBatchRepository;
import com.gauri.vanguard_hr.repository.ImportItemRepository;
import com.gauri.vanguard_hr.repository.JobProfileRepository;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class ImportService {

    private static final int MAX_FILES = 100;
    private static final int MAX_ENTRIES = 300;
    private static final long MAX_FILE_BYTES = ResumeTextExtractor.MAX_BYTES;
    private static final long MAX_TOTAL_BYTES = 80L * 1024 * 1024;

    /** A file found in the upload. bytes is null when the file was rejected and problem says why. */
    private record PendingResume(String fileName, byte[] bytes, String problem) {
    }

    private final ImportBatchRepository batchRepository;
    private final ImportItemRepository itemRepository;
    private final JobProfileRepository jobProfileRepository;
    private final ImportWorker importWorker;
    private final BlindMasking blindMasking;

    public ImportService(ImportBatchRepository batchRepository,
                         ImportItemRepository itemRepository,
                         JobProfileRepository jobProfileRepository,
                         ImportWorker importWorker,
                         BlindMasking blindMasking) {
        this.batchRepository = batchRepository;
        this.itemRepository = itemRepository;
        this.jobProfileRepository = jobProfileRepository;
        this.importWorker = importWorker;
        this.blindMasking = blindMasking;
    }

    public ImportBatchDTO startImport(Long jobProfileId, List<MultipartFile> files) {
        JobProfile job = jobProfileRepository.findOneById(jobProfileId)
                .orElseThrow(() -> new NotFoundException("Job profile not found."));

        List<MultipartFile> chosen = files == null ? List.of()
                : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (chosen.isEmpty()) {
            throw new BadRequestException("Choose at least one PDF or ZIP file.");
        }

        List<PendingResume> resumes = new ArrayList<>();
        long[] totalBytes = {0};
        int[] entryCount = {0};
        for (MultipartFile file : chosen) {
            collect(file, resumes, totalBytes, entryCount);
        }

        if (resumes.isEmpty()) {
            throw new BadRequestException("No files were found to import.");
        }
        if (resumes.size() > MAX_FILES) {
            throw new BadRequestException("Too many files. The limit is " + MAX_FILES + " resumes per import.");
        }

        ImportBatch batch = new ImportBatch();
        batch.setJobProfileId(job.getId());
        batch.setJobProfileTitle(job.getTitle());
        batch.setTotalFiles(resumes.size());
        batch.setCreatedBy(currentUser());
        batch = batchRepository.save(batch);

        List<ImportItem> items = new ArrayList<>();
        for (PendingResume resume : resumes) {
            ImportItem item = new ImportItem();
            item.setBatchId(batch.getId());
            item.setFileName(resume.fileName());
            if (resume.problem() != null) {
                item.setStage(ImportItemStage.FAILED);
                item.setMessage(resume.problem());
            }
            items.add(itemRepository.save(item));
        }

        // Start the work only after everything is saved, so the workers always find their rows.
        for (int i = 0; i < resumes.size(); i++) {
            PendingResume resume = resumes.get(i);
            if (resume.bytes() == null) {
                continue;
            }
            ImportItem item = items.get(i);
            try {
                importWorker.process(item.getId(), resume.bytes(), resume.fileName());
            } catch (TaskRejectedException e) {
                item.setStage(ImportItemStage.FAILED);
                item.setMessage("The import queue is full. Try again in a minute.");
                itemRepository.save(item);
            }
        }

        return get(batch.getId());
    }

    public ImportBatchDTO get(Long id) {
        ImportBatch batch = batchRepository.findOneById(id)
                .orElseThrow(() -> new NotFoundException("Import not found."));
        return toDto(batch, itemRepository.findByBatchIdOrderByIdAsc(id), true);
    }

    public List<ImportBatchDTO> recent() {
        return batchRepository.findTop5ByOrderByIdDesc().stream()
                .map(batch -> toDto(batch, itemRepository.findByBatchIdOrderByIdAsc(batch.getId()), false))
                .toList();
    }

    private void collect(MultipartFile file, List<PendingResume> out, long[] totalBytes, int[] entryCount) {
        String name = baseName(file.getOriginalFilename());
        String lower = name.toLowerCase();
        try {
            if (lower.endsWith(".zip")) {
                readZip(file.getInputStream(), out, totalBytes, entryCount);
            } else if (lower.endsWith(".pdf")) {
                addFile(name, file.getBytes(), out, totalBytes);
            } else {
                out.add(new PendingResume(name, null, "Only PDF and ZIP files are supported."));
            }
        } catch (IOException e) {
            out.add(new PendingResume(name, null, "The file could not be read."));
        }
    }

    private void readZip(InputStream in, List<PendingResume> out, long[] totalBytes, int[] entryCount)
            throws IOException {
        try (ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String path = entry.getName();
                String name = baseName(path);
                if (name.startsWith(".") || path.startsWith("__MACOSX")) {
                    continue;
                }
                if (++entryCount[0] > MAX_ENTRIES) {
                    throw new BadRequestException("The ZIP contains too many files.");
                }
                addFile(name, readLimited(zip, name), out, totalBytes);
            }
        }
    }

    /** Reads one ZIP entry and stops with an error if it is larger than a resume should be. */
    private byte[] readLimited(InputStream in, String name) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > MAX_FILE_BYTES) {
                throw new BadRequestException("A file in the ZIP is larger than 5 MB: " + name);
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private void addFile(String name, byte[] data, List<PendingResume> out, long[] totalBytes) {
        totalBytes[0] += data.length;
        if (totalBytes[0] > MAX_TOTAL_BYTES) {
            throw new BadRequestException("The files add up to more than 80 MB.");
        }
        if (!name.toLowerCase().endsWith(".pdf")) {
            out.add(new PendingResume(name, null, "Only PDF resumes are supported."));
        } else if (data.length > MAX_FILE_BYTES) {
            out.add(new PendingResume(name, null, "That PDF is larger than 5 MB."));
        } else {
            out.add(new PendingResume(name, data, null));
        }
    }

    private String baseName(String path) {
        if (path == null) {
            return "file";
        }
        String normalized = path.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String name = slash >= 0 ? normalized.substring(slash + 1) : normalized;
        return name.isBlank() ? "file" : name;
    }

    private String currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return "system";
        }
        return authentication.getName();
    }

    private ImportBatchDTO toDto(ImportBatch batch, List<ImportItem> items, boolean withItems) {
        int imported = 0;
        int skipped = 0;
        int failed = 0;
        boolean finished = !items.isEmpty();
        for (ImportItem item : items) {
            switch (item.getStage()) {
                case DONE -> imported++;
                case SKIPPED -> skipped++;
                case FAILED -> failed++;
                default -> { }
            }
            if (!item.getStage().isTerminal()) {
                finished = false;
            }
        }

        List<ImportItemDTO> itemDtos = withItems
                                ? items.stream().map(item -> new ImportItemDTO(
                        item.getId(),
                        blindMasking.active() ? "Resume file " + item.getId() : item.getFileName(),
                        item.getStage().name(),
                        item.getCandidateName() == null
                                ? null : blindMasking.name(item.getCandidateId(), item.getCandidateName()),
                        item.getCandidateId(), item.getEvaluationId(), item.getMessage())).toList()
                : List.of();

        return new ImportBatchDTO(batch.getId(), batch.getJobProfileId(), batch.getJobProfileTitle(),
                batch.getTotalFiles(), imported, skipped, failed, finished,
                batch.getCreatedBy(), batch.getCreatedAt(), itemDtos);
    }
}