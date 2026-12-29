package com.shervin_hms_project.hms.controller;

import com.shervin_hms_project.hms.dto.common.DashboardResponse;
import com.shervin_hms_project.hms.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    /** Any signed-in user. The service leaves out every total the user may not view. */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public DashboardResponse get() {
        return dashboardService.get();
    }
}
