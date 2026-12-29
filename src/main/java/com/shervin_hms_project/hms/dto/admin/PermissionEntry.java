package com.shervin_hms_project.hms.dto.admin;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PermissionEntry {

    @NotBlank
    private String module;

    @NotNull
    private Boolean enabled;

    @NotNull
    @Builder.Default
    private Map<@NotBlank String, @NotNull Boolean> actions = new LinkedHashMap<>();
}
