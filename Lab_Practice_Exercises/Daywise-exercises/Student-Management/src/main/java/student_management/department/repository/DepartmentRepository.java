package student_management.department.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import student_management.department.Department;

public interface DepartmentRepository extends JpaRepository<Department, Integer> {
}
