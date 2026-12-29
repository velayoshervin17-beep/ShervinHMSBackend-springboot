package com.shervin_hms_project.hms.controller.nursing;

import com.shervin_hms_project.hms.dto.nursing.NurseBoardResponse;
import com.shervin_hms_project.hms.dto.nursing.NurseCandidatesResponse;
import com.shervin_hms_project.hms.dto.nursing.NurseCoverResponse;
import com.shervin_hms_project.hms.dto.nursing.SaveNurseCoversRequest;
import com.shervin_hms_project.hms.service.nursing.NurseBoardService;
import com.shervin_hms_project.hms.service.nursing.NurseCoverService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class NurseBoardController {

    private final NurseBoardService boardService;
    private final NurseCoverService coverService;

    @GetMapping("/api/nurse-assignments/board")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'VIEW')")
    public NurseBoardResponse getBoard(
            @RequestParam(required = false) Long wardId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam String shift) {
        return boardService.getBoard(wardId, date, shift);
    }

    @GetMapping("/api/nurse-assignments/candidates")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public NurseCandidatesResponse getCandidates(
            @RequestParam(required = false) Long admissionId,
            @RequestParam(required = false) Long wardId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam String shift) {
        return boardService.getCandidates(admissionId, wardId, date, shift);
    }

    @PostMapping("/api/nurse-covers")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public List<NurseCoverResponse> saveCovers(@Valid @RequestBody SaveNurseCoversRequest request) {
        return coverService.save(request);
    }

    @PostMapping("/api/nurse-covers/{coverId}/end")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public NurseCoverResponse endCover(@PathVariable Long coverId) {
        return coverService.end(coverId);
    }
}
