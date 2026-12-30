package com.wipro.studentservice.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.wipro.studentservice.client.CourseClient;
import com.wipro.studentservice.model.Student;
import com.wipro.studentservice.service.StudentService;

@RestController
@RequestMapping("/students")
public class StudentController {

    private final StudentService studentService;
    private final CourseClient courseClient;

    public StudentController(StudentService studentService, CourseClient courseClient) {
        this.studentService = studentService;
        this.courseClient = courseClient;
    }

    @GetMapping("/courses")
    public ResponseEntity<String> getCourses() {
        return courseClient.getCourses();
    }

    @GetMapping
    public List<Student> getAllStudents() {
        return studentService.getAllStudents();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Student> getStudentById(@PathVariable Integer id) {
        return studentService.getStudentById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public Student createStudent(@Valid @RequestBody Student student) {
        return studentService.saveStudent(student);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Student> updateStudent(
            @PathVariable Integer id,
            @Valid @RequestBody Student updatedStudent) {
        return studentService.updateStudent(id, updatedStudent)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStudent(@PathVariable Integer id) {
        return studentService.deleteStudent(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @GetMapping("/department/{department}")
    public List<Student> getStudentsByDepartment(@PathVariable String department) {
        return studentService.getStudentsByDepartment(department);
    }

    @GetMapping("/marks/{marks}")
    public List<Student> getStudentsByMarks(@PathVariable double marks) {
        return studentService.getStudentsByMarks(marks);
    }

    @GetMapping("/search/{name}")
    public List<Student> searchStudents(@PathVariable String name) {
        return studentService.searchStudentsByName(name);
    }
}
