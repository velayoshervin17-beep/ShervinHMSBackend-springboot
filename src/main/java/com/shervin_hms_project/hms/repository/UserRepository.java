package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    @Override
    @EntityGraph(attributePaths = {"role", "employee"})
    Page<User> findAll(Specification<User> matching, Pageable pageable);

    long countByRoleId(Long roleId);

    /** Signing in is not an edit, so the updated-at and modified-by fields stay as they are. */
    @Modifying
    @Transactional
    @Query("update User u set u.lastLoginAt = :at where u.id = :id")
    void recordLogin(@Param("id") Long id, @Param("at") LocalDateTime at);

    @Modifying
    @Transactional
    @Query("update User u set u.mustChangePassword = true where u.id = :id")
    void requirePasswordChange(@Param("id") Long id);
    @EntityGraph(attributePaths = "role")
    Optional<User> findByEmail(String email);

    @EntityGraph(attributePaths = {"role", "role.permissions", "employee"})
    Optional<User> findDetailedByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByIsActiveTrue();

    List<User> findByRole_NameIgnoreCaseAndIsActiveTrue(String roleName);

    /** The active users whose role allows an action, such as MANAGE of STAFF_LEAVE. */
    @Query("""
            select u.id from User u join u.role.permissions permission join permission.actions allowed
            where u.isActive = true and permission.module = :module and permission.enabled = true
              and allowed.action = :action and allowed.allowed = true""")
    List<Long> findActiveIdsAllowed(@Param("module") String module, @Param("action") String action);

    Optional<User> findByIdAndIsActiveTrue(Long id);

    Optional<User> findByEmployeeId(Long employeeId);

    Optional<User> findByEmployeeIdAndIsActiveTrue(Long employeeId);
}
