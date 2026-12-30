
package student_management.controller;

import student_management.exception.DuplicateStudentException;
import student_management.exception.InvalidMarksException;
import student_management.exception.StudentNotFoundException;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

import student_management.model.Student;
import student_management.repository.StudentRepository;

import jakarta.validation.Valid;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/students")
@Tag(
    name = "Student Management",
    description = "APIs for managing student details"
)
public class StudentController {

    private final StudentRepository studentRepository;

    public StudentController(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    // GET all students
    @Operation(
        summary = "Get all students",
        description = "Retrieves the list of all students"
    )
    @GetMapping
    public List<Student> getAllStudents() {
        return studentRepository.findAll();
    }

    // GET student by ID
    @Operation(
        summary = "Get student by ID",
        description = "Retrieves student details using student ID"
    )
    @GetMapping("/{id}")
    public ResponseEntity<Student> getStudentById(@PathVariable int id) {
        return studentRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new StudentNotFoundException("Student not found: " + id));
    }

    // POST - Add student
    @Operation(
        summary = "Add a new student",
        description = "Creates and saves a new student in the database"
    )
    @PostMapping
    public Student addStudent(@Valid @RequestBody Student student) {
        if (studentRepository.existsById(student.getStudentId())) {
            throw new DuplicateStudentException("Student ID already exists: " + student.getStudentId());
        }
        return studentRepository.save(student);
    }

    // PUT - Update student
    @Operation(
        summary = "Update student details",
        description = "Updates an existing student's details using student ID"
    )
    @PutMapping("/{id}")
    public ResponseEntity<Student> updateStudent(
            @PathVariable int id,
            @Valid @RequestBody Student updatedStudent) {

        return studentRepository.findById(id)
                .map(student -> {
                    student.setStudentName(updatedStudent.getStudentName());
                    student.setDepartment(updatedStudent.getDepartment());
                    student.setEmail(updatedStudent.getEmail());
                    student.setMarks(updatedStudent.getMarks());

                    return ResponseEntity.ok(studentRepository.save(student));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // DELETE - Delete student
    @Operation(
        summary = "Delete student",
        description = "Deletes a student using student ID"
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteStudent(@PathVariable int id) {

        if (studentRepository.existsById(id)) {
            studentRepository.deleteById(id);
            return ResponseEntity.ok("Student deleted successfully");
        }

        return ResponseEntity.notFound().build();
    }

    // Find students by department
    @Operation(
        summary = "Find students by department",
        description = "Retrieves students belonging to a particular department"
    )
    @GetMapping("/department/{department}")
    public List<Student> getStudentsByDepartment(
            @PathVariable String department) {
        return studentRepository.findByDepartment(department);
    }

    // Find students with marks greater than a given value
    @Operation(
        summary = "Find students by marks",
        description = "Retrieves students whose marks are greater than the given value"
    )
    @GetMapping("/marks/{marks}")
    public List<Student> getStudentsByMarks(
            @PathVariable double marks) {
        if (marks < 0 || marks > 100) {
            throw new InvalidMarksException("Marks must be between 0 and 100");
        }
        return studentRepository.findByMarksGreaterThan(marks);
    }

    // Search students by name
    @Operation(
        summary = "Search students by name",
        description = "Searches for students using their name"
    )
    @GetMapping("/search/{name}")
    public List<Student> searchStudents(
            @PathVariable String name) {
        return studentRepository.findByStudentNameContainingIgnoreCase(name);
    }
}
