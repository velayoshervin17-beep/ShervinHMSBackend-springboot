package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long> {

    List<Room> findByWardIdOrderByNumberAsc(Long wardId);

    Optional<Room> findByWardIdAndNumberIgnoreCase(Long wardId, String number);
}
