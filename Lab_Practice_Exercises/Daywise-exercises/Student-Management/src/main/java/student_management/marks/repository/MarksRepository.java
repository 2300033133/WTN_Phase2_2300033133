package student_management.marks.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import student_management.marks.Marks;

public interface MarksRepository extends JpaRepository<Marks, Integer> {
}
