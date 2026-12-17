package com.example.demo.repository;

import com.example.demo.model.Issue;
import com.example.demo.model.IssueStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface IssueRepository extends JpaRepository<Issue, Long>, JpaSpecificationExecutor<Issue> {

    Optional<Issue> findByTrackingNumber(String trackingNumber);

    Page<Issue> findByResidentId(Long residentId, Pageable pageable);

    Page<Issue> findByAssignedStaffId(Long staffId, Pageable pageable);

    Page<Issue> findByAssignedStaffIdAndDepartmentId(Long staffId, Long departmentId, Pageable pageable);

    Page<Issue> findByDepartmentId(Long departmentId, Pageable pageable);

    @Query("SELECT i FROM Issue i WHERE i.department.id = :departmentId AND i.status NOT IN :terminalStatuses")
    Page<Issue> findByDepartmentIdAndStatusNotIn(
            @Param("departmentId") Long departmentId,
            @Param("terminalStatuses") Collection<IssueStatus> terminalStatuses,
            Pageable pageable
    );

    @Query("SELECT i FROM Issue i WHERE i.department.id = :departmentId AND (i.assignedStaff.id = :staffId OR i.status NOT IN ('CLOSED', 'REJECTED'))")
    Page<Issue> findStaffAndDepartmentQueue(
            @Param("staffId") Long staffId,
            @Param("departmentId") Long departmentId,
            Pageable pageable
    );

    List<Issue> findByStatusNotInAndSlaDeadlineBeforeAndIsOverdueFalse(
            Collection<IssueStatus> terminalStatuses,
            LocalDateTime deadline
    );

    List<Issue> findByStatusAndResolvedAtBefore(
            IssueStatus status,
            LocalDateTime threshold
    );

    @Query("SELECT i FROM Issue i WHERE i.category.id = :categoryId " +
           "AND i.status NOT IN :excludedStatuses " +
           "AND i.latitude BETWEEN :minLat AND :maxLat " +
           "AND i.longitude BETWEEN :minLon AND :maxLon")
    List<Issue> findCandidatesInBoundingBox(
            @Param("categoryId") Long categoryId,
            @Param("excludedStatuses") Collection<IssueStatus> excludedStatuses,
            @Param("minLat") Double minLat,
            @Param("maxLat") Double maxLat,
            @Param("minLon") Double minLon,
            @Param("maxLon") Double maxLon
    );

    Long countByStatus(IssueStatus status);

    Long countByDepartmentId(Long departmentId);

    Long countByDepartmentIdAndStatus(Long departmentId, IssueStatus status);

    Long countByDepartmentIdAndIsOverdueTrue(Long departmentId);

    Long countByIsOverdueTrue();

    @Query("SELECT i FROM Issue i WHERE i.status NOT IN :excludedStatuses ORDER BY i.createdAt DESC")
    List<Issue> findUnresolvedIssues(@Param("excludedStatuses") Collection<IssueStatus> excludedStatuses);
}
