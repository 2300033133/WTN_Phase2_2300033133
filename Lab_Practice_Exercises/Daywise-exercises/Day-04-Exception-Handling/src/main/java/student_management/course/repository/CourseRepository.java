package student_management.course.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import student_management.course.Course;

public interface CourseRepository extends JpaRepository<Course, Integer> {
}
