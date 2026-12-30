package com.payroll.repository;

import com.payroll.entity.AttendanceOwnershipAudit;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface AttendanceOwnershipAuditRepository
        extends Repository<AttendanceOwnershipAudit, Long> {

    <S extends AttendanceOwnershipAudit> S save(S entity);

    List<AttendanceOwnershipAudit> findAll();

    long count();
}
