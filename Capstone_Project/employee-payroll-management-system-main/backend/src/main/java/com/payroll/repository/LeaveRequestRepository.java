package com.payroll.repository;

import com.payroll.entity.LeaveRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select leaveRequest from LeaveRequest leaveRequest where leaveRequest.id = :id")
    Optional<LeaveRequest> findByIdForUpdate(Long id);

    Page<LeaveRequest> findByEmployeeId(Long employeeId, Pageable pageable);

    Page<LeaveRequest> findByStatus(LeaveRequest.LeaveStatus status, Pageable pageable);

    List<LeaveRequest> findByEmployeeIdAndStatusAndStartDateBetween(
            Long employeeId, LeaveRequest.LeaveStatus status, LocalDate start, LocalDate end);

    @Query("select leaveRequest from LeaveRequest leaveRequest "
            + "where leaveRequest.employee.id = :employeeId "
            + "and leaveRequest.status = :status "
            + "and leaveRequest.startDate <= :yearEnd "
            + "and leaveRequest.endDate >= :yearStart")
    List<LeaveRequest> findByEmployeeIdAndStatusOverlappingYear(
            @Param("employeeId") Long employeeId,
            @Param("status") LeaveRequest.LeaveStatus status,
            @Param("yearStart") LocalDate yearStart,
            @Param("yearEnd") LocalDate yearEnd);

    @Query("select leaveRequest from LeaveRequest leaveRequest "
            + "where leaveRequest.employee.id = :employeeId "
            + "and leaveRequest.status = :status "
            + "and leaveRequest.startDate <= :endDate "
            + "and leaveRequest.endDate >= :startDate")
    List<LeaveRequest> findApprovedLeavesOverlappingMonth(
            @Param("employeeId") Long employeeId,
            @Param("status") LeaveRequest.LeaveStatus status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select leaveRequest from LeaveRequest leaveRequest "
            + "where leaveRequest.employee.id = :employeeId "
            + "and leaveRequest.status in :statuses "
            + "and leaveRequest.startDate <= :endDate "
            + "and leaveRequest.endDate >= :startDate")
    List<LeaveRequest> findOverlappingRequests(
            @Param("employeeId") Long employeeId,
            @Param("statuses") List<LeaveRequest.LeaveStatus> statuses,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    List<LeaveRequest> findByEmployeeIdAndStatus(Long employeeId, LeaveRequest.LeaveStatus status);
}
