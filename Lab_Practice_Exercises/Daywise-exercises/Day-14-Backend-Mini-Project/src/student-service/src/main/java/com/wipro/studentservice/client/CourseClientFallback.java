package com.wipro.studentservice.client;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class CourseClientFallback implements CourseClient {

    @Override
    public ResponseEntity<String> getCourses() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.TEXT_PLAIN)
                .body("Course Service is currently unavailable. Please try again later.");
    }
}
