package com.wipro.studentservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient(name = "course-service", fallback = CourseClientFallback.class)
public interface CourseClient {

    @GetMapping("/courses")
    ResponseEntity<String> getCourses();
}
