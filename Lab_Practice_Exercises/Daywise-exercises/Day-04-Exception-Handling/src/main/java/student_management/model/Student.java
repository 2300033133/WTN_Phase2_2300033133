package student_management.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.Valid;


@Entity
public class Student {

   @Id
private int studentId;

@NotBlank(message = "Student name is required")
private String studentName;

@NotBlank(message = "Department is required")
private String department;

@NotBlank(message = "Email is required")
@Email(message = "Enter a valid email address")
private String email;

@Min(value = 0, message = "Marks cannot be negative")
@jakarta.validation.constraints.Max(value = 100, message = "Marks cannot exceed 100")
private double marks;

    public Student() {
    }

    public Student(int studentId, String studentName,
                   String department, String email, double marks) {
        this.studentId = studentId;
        this.studentName = studentName;
        this.department = department;
        this.email = email;
        this.marks = marks;
    }

    public int getStudentId() {
        return studentId;
    }

    public void setStudentId(int studentId) {
        this.studentId = studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public void setStudentName(String studentName) {
        this.studentName = studentName;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public double getMarks() {
        return marks;
    }

    public void setMarks(double marks) {
        this.marks = marks;
    }
}