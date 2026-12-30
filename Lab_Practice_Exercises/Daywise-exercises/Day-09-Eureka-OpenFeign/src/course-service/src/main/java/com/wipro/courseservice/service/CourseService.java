package com.wipro.courseservice.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.wipro.courseservice.model.Course;
import com.wipro.courseservice.repository.CourseRepository;

@Service
public class CourseService {

    private final CourseRepository courseRepository;

    public CourseService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    public List<Course> getAllCourses() {
        return courseRepository.findAll();
    }

    public Course createCourse(Course course) {
        return courseRepository.save(course);
    }
}
