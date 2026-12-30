package com.wipro.studentservice.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.wipro.studentservice.messaging.StudentEventProducer;
import com.wipro.studentservice.model.Student;
import com.wipro.studentservice.repository.StudentRepository;

@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final StudentEventProducer studentEventProducer;

    public StudentService(StudentRepository studentRepository, StudentEventProducer studentEventProducer) {
        this.studentRepository = studentRepository;
        this.studentEventProducer = studentEventProducer;
    }

    public List<Student> getAllStudents() {
        return studentRepository.findAll();
    }

    public Optional<Student> getStudentById(Integer id) {
        return studentRepository.findById(id);
    }

    public Student saveStudent(Student student) {
        Student savedStudent = studentRepository.save(student);
        studentEventProducer.publishRegistration(savedStudent);
        return savedStudent;
    }

    public Optional<Student> updateStudent(Integer id, Student updatedStudent) {
        return studentRepository.findById(id)
                .map(student -> {
                    student.setStudentName(updatedStudent.getStudentName());
                    student.setDepartment(updatedStudent.getDepartment());
                    student.setEmail(updatedStudent.getEmail());
                    student.setMarks(updatedStudent.getMarks());
                    return studentRepository.save(student);
                });
    }

    public boolean deleteStudent(Integer id) {
        if (!studentRepository.existsById(id)) {
            return false;
        }

        studentRepository.deleteById(id);
        return true;
    }

    public List<Student> getStudentsByDepartment(String department) {
        return studentRepository.findByDepartment(department);
    }

    public List<Student> getStudentsByMarks(double marks) {
        return studentRepository.findByMarksGreaterThan(marks);
    }

    public List<Student> searchStudentsByName(String name) {
        return studentRepository.findByStudentNameContainingIgnoreCase(name);
    }
}
