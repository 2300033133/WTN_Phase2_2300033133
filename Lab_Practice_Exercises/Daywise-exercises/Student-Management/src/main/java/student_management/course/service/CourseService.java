package student_management.course.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import student_management.course.Course;
import student_management.course.repository.CourseRepository;

@Service
public class CourseService {

    private final CourseRepository courseRepository;

    public CourseService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    public List<Course> getAllCourses() {
        return courseRepository.findAll();
    }

    public Optional<Course> getCourseById(Integer id) {
        return courseRepository.findById(id);
    }

    public Course saveCourse(Course course) {
        return courseRepository.save(course);
    }

    public void deleteCourse(Integer id) {
        courseRepository.deleteById(id);
    }

    public boolean courseExists(Integer id) {
        return courseRepository.existsById(id);
    }
}
