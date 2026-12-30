package com.wipro.courseservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wipro.courseservice.model.Course;

public interface CourseRepository extends JpaRepository<Course, Integer> {
}
