package com.shervin_hms_project.hms.controller.ward;

import com.shervin_hms_project.hms.dto.ward.SaveBedRequest;
import com.shervin_hms_project.hms.dto.ward.SaveRoomRequest;
import com.shervin_hms_project.hms.dto.ward.SaveWardRequest;
import com.shervin_hms_project.hms.dto.ward.UpdateBedStatusRequest;
import com.shervin_hms_project.hms.dto.ward.WardBedsResponse;
import com.shervin_hms_project.hms.dto.ward.WardResponse;
import com.shervin_hms_project.hms.service.ward.WardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class WardController {

    private static final String CAN_VIEW = "@rbac.can('WARDS_BEDS', 'VIEW') or @rbac.can('WARD_ROOM_SETUP', 'VIEW')";

    private final WardService wardService;

    @GetMapping("/wards")
    @PreAuthorize(CAN_VIEW)
    public List<WardResponse> getWards() {
        return wardService.getWards();
    }

    @GetMapping("/wards/{id}/beds")
    @PreAuthorize(CAN_VIEW)
    public WardBedsResponse getBeds(@PathVariable Long id) {
        return wardService.getBeds(id);
    }

    @PatchMapping("/beds/{id}/status")
    @PreAuthorize("@rbac.can('WARDS_BEDS', 'WRITE')")
    public WardBedsResponse updateBedStatus(@PathVariable Long id, @Valid @RequestBody UpdateBedStatusRequest request) {
        return wardService.updateBedStatus(id, request.status());
    }

    @PostMapping("/wards")
    @PreAuthorize("@rbac.can('WARD_ROOM_SETUP', 'MANAGE')")
    @ResponseStatus(HttpStatus.CREATED)
    public WardBedsResponse createWard(@Valid @RequestBody SaveWardRequest request) {
        return wardService.saveWard(null, request);
    }

    @PutMapping("/wards/{id}")
    @PreAuthorize("@rbac.can('WARD_ROOM_SETUP', 'MANAGE')")
    public WardBedsResponse updateWard(@PathVariable Long id, @Valid @RequestBody SaveWardRequest request) {
        return wardService.saveWard(id, request);
    }

    @PostMapping("/rooms")
    @PreAuthorize("@rbac.can('WARD_ROOM_SETUP', 'MANAGE')")
    @ResponseStatus(HttpStatus.CREATED)
    public WardBedsResponse createRoom(@Valid @RequestBody SaveRoomRequest request) {
        return wardService.saveRoom(null, request);
    }

    @PutMapping("/rooms/{id}")
    @PreAuthorize("@rbac.can('WARD_ROOM_SETUP', 'MANAGE')")
    public WardBedsResponse updateRoom(@PathVariable Long id, @Valid @RequestBody SaveRoomRequest request) {
        return wardService.saveRoom(id, request);
    }

    @PostMapping("/beds")
    @PreAuthorize("@rbac.can('WARD_ROOM_SETUP', 'MANAGE')")
    @ResponseStatus(HttpStatus.CREATED)
    public WardBedsResponse createBed(@Valid @RequestBody SaveBedRequest request) {
        return wardService.saveBed(null, request);
    }

    @PutMapping("/beds/{id}")
    @PreAuthorize("@rbac.can('WARD_ROOM_SETUP', 'MANAGE')")
    public WardBedsResponse updateBed(@PathVariable Long id, @Valid @RequestBody SaveBedRequest request) {
        return wardService.saveBed(id, request);
    }
}
