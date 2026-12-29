package com.shervin_hms_project.hms.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PermissionDto {
    private String module;
    private String label;
    private boolean enabled;
    private Map<String, Boolean> actions;
}
