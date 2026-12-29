package com.shervin_hms_project.hms.service.ward;

import com.shervin_hms_project.hms.dto.ward.SaveBedRequest;
import com.shervin_hms_project.hms.dto.ward.SaveRoomRequest;
import com.shervin_hms_project.hms.dto.ward.SaveWardRequest;
import com.shervin_hms_project.hms.dto.ward.WardBedsResponse;
import com.shervin_hms_project.hms.dto.ward.WardResponse;
import com.shervin_hms_project.hms.enums.BedStatus;

import java.util.List;

/** Every change answers with the ward as it is now, so the screen can redraw. */
public interface WardService {

    List<WardResponse> getWards();

    WardBedsResponse getBeds(Long wardId);

    WardBedsResponse saveWard(Long wardId, SaveWardRequest request);

    WardBedsResponse saveRoom(Long roomId, SaveRoomRequest request);

    WardBedsResponse saveBed(Long bedId, SaveBedRequest request);

    WardBedsResponse updateBedStatus(Long bedId, BedStatus status);
}
