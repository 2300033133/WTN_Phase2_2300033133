package student_management.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import student_management.model.Student;
import student_management.repository.StudentRepository;

/** Pagination and sorting, e.g. /student-pages?page=0&size=5&sortBy=marks */
@RestController
@RequestMapping("/student-pages")
public class StudentPageController {

    private final StudentRepository repository;

    public StudentPageController(StudentRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public Page<Student> page(@RequestParam(name = "page", defaultValue = "0") int page,
                              @RequestParam(name = "size", defaultValue = "5") int size,
                              @RequestParam(name = "sortBy", defaultValue = "studentId") String sortBy) {
        return repository.findAll(PageRequest.of(page, size, Sort.by(sortBy)));
    }
}
