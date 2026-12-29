package com.shervin_hms_project.hms.service.ward;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.ward.SaveBedRequest;
import com.shervin_hms_project.hms.dto.ward.SaveRoomRequest;
import com.shervin_hms_project.hms.dto.ward.SaveWardRequest;
import com.shervin_hms_project.hms.dto.ward.WardBedsResponse;
import com.shervin_hms_project.hms.dto.ward.WardResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.AdmissionRequest;
import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.entity.Room;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.BedStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.AdmissionRequestRepository;
import com.shervin_hms_project.hms.repository.BedRepository;
import com.shervin_hms_project.hms.repository.RoomRepository;
import com.shervin_hms_project.hms.repository.WardRepository;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.service.nursing.NurseDutyService;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class WardServiceImpl implements WardService {

    private static final String OCCUPIED = "OCCUPIED";
    private static final String RESERVED = "RESERVED";

    private final WardRepository wardRepository;
    private final RoomRepository roomRepository;
    private final BedRepository bedRepository;
    private final AdmissionRepository admissionRepository;
    private final AdmissionRequestRepository admissionRequestRepository;
    private final NurseDutyService dutyService;
    private final RbacPermissionEvaluator rbac;
    private final AuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public List<WardResponse> getWards() {
        Map<Long, List<Bed>> bedsByWard = bedRepository.findAllWithRoom().stream()
                .collect(Collectors.groupingBy(bed -> bed.getRoom().getWard().getId()));
        Map<Long, Long> roomsByWard = roomRepository.findAll().stream()
                .collect(Collectors.groupingBy(room -> room.getWard().getId(), Collectors.counting()));
        Set<Long> occupied = admissionRepository.findBedIdsByStatus(AdmissionStatus.ADMITTED);
        Set<Long> reserved = reservations().keySet();
        return wardRepository.findAllByOrderByNameAsc().stream()
                .map(ward -> toResponse(ward, roomsByWard.getOrDefault(ward.getId(), 0L).intValue(),
                        bedsByWard.getOrDefault(ward.getId(), List.of()), occupied, reserved))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public WardBedsResponse getBeds(Long wardId) {
        return toBedsResponse(findWard(wardId));
    }

    @Override
    @Transactional
    public WardBedsResponse saveWard(Long wardId, SaveWardRequest request) {
        Ward ward = wardId == null ? new Ward() : findWard(wardId);
        String name = request.name().trim();
        requireUnused(wardRepository.findByNameIgnoreCase(name).map(Ward::getId).orElse(null), wardId,
                "Another ward already has this name");
        boolean active = !Boolean.FALSE.equals(request.active());
        if (!active && wardId != null
                && admissionRepository.existsByBedRoomWardIdAndStatus(wardId, AdmissionStatus.ADMITTED)) {
            throw new HmsDomainException(CONFLICT, "Move or discharge the patients in this ward first");
        }
        ward.setName(name);
        ward.setFloor(TextValues.trimToNull(request.floor()));
        ward.setType(TextValues.trimToNull(request.type()));
        ward.setActive(active);
        Ward saved = wardRepository.saveAndFlush(ward);
        audit("WARD_ROOM_SETUP", "SAVE_WARD", "WARD", saved.getId(), Map.of(), Map.of("name", name, "active", active));
        return toBedsResponse(saved);
    }

    @Override
    @Transactional
    public WardBedsResponse saveRoom(Long roomId, SaveRoomRequest request) {
        Room room = roomId == null
                ? Room.builder().ward(findWard(request.wardId())).build()
                : roomRepository.findById(roomId)
                        .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Room not found"));
        String number = request.number().trim();
        requireUnused(roomRepository.findByWardIdAndNumberIgnoreCase(room.getWard().getId(), number)
                .map(Room::getId).orElse(null), roomId, "This ward already has a room with this number");
        boolean active = !Boolean.FALSE.equals(request.active());
        if (!active && roomId != null
                && admissionRepository.existsByBedRoomIdAndStatus(roomId, AdmissionStatus.ADMITTED)) {
            throw new HmsDomainException(CONFLICT, "Move or discharge the patients in this room first");
        }
        room.setNumber(number);
        room.setType(TextValues.trimToNull(request.type()));
        room.setActive(active);
        Room saved = roomRepository.saveAndFlush(room);
        audit("WARD_ROOM_SETUP", "SAVE_ROOM", "ROOM", saved.getId(), Map.of(),
                Map.of("wardId", saved.getWard().getId(), "number", number, "active", active));
        return toBedsResponse(saved.getWard());
    }

    @Override
    @Transactional
    public WardBedsResponse saveBed(Long bedId, SaveBedRequest request) {
        Bed bed = bedId == null
                ? Bed.builder().room(roomRepository.findById(request.roomId())
                        .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Room not found"))).build()
                : lockBed(bedId);
        String number = request.number().trim();
        requireUnused(bedRepository.findByRoomIdAndNumberIgnoreCase(bed.getRoom().getId(), number)
                .map(Bed::getId).orElse(null), bedId, "This room already has a bed with this number");
        bed.setNumber(number);
        Bed saved = bedRepository.saveAndFlush(bed);
        audit("WARD_ROOM_SETUP", "SAVE_BED", "BED", saved.getId(), Map.of(),
                Map.of("roomId", saved.getRoom().getId(), "number", number));
        return toBedsResponse(saved.getRoom().getWard());
    }

    @Override
    @Transactional
    public WardBedsResponse updateBedStatus(Long bedId, BedStatus status) {
        Bed bed = lockBed(bedId);
        if (admissionRepository.existsByBedIdAndStatus(bedId, AdmissionStatus.ADMITTED)) {
            throw new HmsDomainException(CONFLICT, "The bed is occupied. Transfer or discharge the patient first");
        }
        if (admissionRequestRepository.findByReservedBedId(bedId).isPresent()) {
            throw new HmsDomainException(CONFLICT, "The bed is reserved. Choose another bed for the request or cancel it first");
        }
        String oldStatus = bed.getStatus().name();
        bed.setStatus(status);
        bedRepository.saveAndFlush(bed);
        audit("WARDS_BEDS", "UPDATE_BED_STATUS", "BED", bedId, Map.of("status", oldStatus), Map.of("status", status.name()));
        return toBedsResponse(bed.getRoom().getWard());
    }

    private Ward findWard(Long wardId) {
        return wardRepository.findById(wardId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Ward not found"));
    }

    private Bed lockBed(Long bedId) {
        return bedRepository.findByIdForUpdate(bedId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Bed not found"));
    }

    private void requireUnused(Long existingId, Long ownId, String message) {
        if (existingId != null && !existingId.equals(ownId)) {
            throw new HmsDomainException(CONFLICT, message);
        }
    }

    private void audit(String module, String action, String entityType, Long entityId,
                       Map<String, Object> oldValues, Map<String, Object> newValues) {
        auditService.log(AuditLogRequest.builder()
                .module(module)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .description(action + " " + entityId)
                .oldValues(oldValues)
                .newValues(newValues)
                .build());
    }

    private WardBedsResponse toBedsResponse(Ward ward) {
        List<Room> rooms = roomRepository.findByWardIdOrderByNumberAsc(ward.getId());
        List<Bed> beds = bedRepository.findByRoomWardIdOrderByNumberAsc(ward.getId());
        Map<Long, Admission> admissions = admissionRepository
                .findByWardAndStatus(ward.getId(), AdmissionStatus.ADMITTED).stream()
                .collect(Collectors.toMap(admission -> admission.getBed().getId(), Function.identity()));
        Map<Long, AdmissionRequest> reservations = reservations();
        boolean showReservations = !reservations.isEmpty() && rbac.can("ADMISSION_REQUESTS", "VIEW");
        boolean showOccupants = !admissions.isEmpty() && rbac.can("ADMISSIONS", "VIEW");
        Map<Long, List<String>> nurses = showOccupants
                ? dutyService.namesNow(admissions.values().stream().map(Admission::getId).toList()) : Map.of();
        Map<Long, List<WardBedsResponse.BedItem>> bedsByRoom = beds.stream().collect(Collectors.groupingBy(
                bed -> bed.getRoom().getId(),
                Collectors.mapping(bed -> {
                    Admission admission = admissions.get(bed.getId());
                    AdmissionRequest held = reservations.get(bed.getId());
                    String status = admission != null ? OCCUPIED : held != null ? RESERVED : bed.getStatus().name();
                    return new WardBedsResponse.BedItem(bed.getId(), bed.getNumber(), status,
                            admission != null && showOccupants ? toOccupant(admission, nurses) : null,
                            held != null && showReservations ? new WardBedsResponse.Reservation(held.getId(),
                                    PersonNames.of(held.getPatient())) : null);
                }, Collectors.toList())));
        return new WardBedsResponse(
                toResponse(ward, rooms.size(), beds, admissions.keySet(), reservations.keySet()),
                rooms.stream()
                        .map(room -> new WardBedsResponse.RoomBeds(room.getId(), room.getNumber(), room.getType(),
                                Boolean.TRUE.equals(room.getActive()), bedsByRoom.getOrDefault(room.getId(), List.of())))
                        .toList());
    }

    private Map<Long, AdmissionRequest> reservations() {
        return admissionRequestRepository.findByReservedBedIsNotNull().stream()
                .collect(Collectors.toMap(request -> request.getReservedBed().getId(), Function.identity()));
    }

    private WardBedsResponse.Occupant toOccupant(Admission admission, Map<Long, List<String>> nurses) {
        return new WardBedsResponse.Occupant(admission.getId(), admission.getAdmissionNo(),
                admission.getPatient().getId(), PersonNames.of(admission.getPatient()), admission.getAdmittedAt(),
                PersonNames.of(admission.getAttendingDoctor().getEmployee()),
                nurses.get(admission.getId()).isEmpty() ? null : String.join(", ", nurses.get(admission.getId())));
    }

    private WardResponse toResponse(Ward ward, int rooms, List<Bed> beds, Set<Long> occupiedIds,
                                    Set<Long> reservedIds) {
        Map<BedStatus, Long> free = beds.stream()
                .filter(bed -> !occupiedIds.contains(bed.getId()) && !reservedIds.contains(bed.getId()))
                .collect(Collectors.groupingBy(Bed::getStatus, Collectors.counting()));
        int reserved = (int) beds.stream().filter(bed -> reservedIds.contains(bed.getId())).count();
        int available = free.getOrDefault(BedStatus.AVAILABLE, 0L).intValue();
        int cleaning = free.getOrDefault(BedStatus.CLEANING, 0L).intValue();
        int maintenance = free.getOrDefault(BedStatus.MAINTENANCE, 0L).intValue();
        return new WardResponse(ward.getId(), ward.getName(), ward.getFloor(), ward.getType(),
                Boolean.TRUE.equals(ward.getActive()), rooms, beds.size(),
                beds.size() - reserved - available - cleaning - maintenance, reserved, available, cleaning, maintenance);
    }
}
