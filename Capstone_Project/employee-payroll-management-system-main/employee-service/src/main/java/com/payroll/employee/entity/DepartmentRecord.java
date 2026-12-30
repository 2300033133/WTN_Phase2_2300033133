package com.payroll.employee.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "departments")
@Getter
public class DepartmentRecord {

    @Id
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    protected DepartmentRecord() {
    }
}
