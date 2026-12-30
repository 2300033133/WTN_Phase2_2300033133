
package student_management.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import student_management.model.Student;
import java.util.List;

public interface StudentRepository extends JpaRepository<Student, Integer> {

    // Find students by department
    List<Student> findByDepartment(String department);

    // Find students whose marks are greater than a value
    List<Student> findByMarksGreaterThan(double marks);

    // Search students by name
    List<Student> findByStudentNameContainingIgnoreCase(String name);
}
