package student_management;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import student_management.model.Student;

class StudentManagementApplicationTests {

    @Test
    void testStudentDetails() {

        Student student = new Student(
                101,
                "Rahul",
                "CSE",
                "rahul@gmail.com",
                85.5
        );

        assertEquals(101, student.getStudentId());
        assertEquals("Rahul", student.getStudentName());
        assertEquals("CSE", student.getDepartment());
        assertEquals("rahul@gmail.com", student.getEmail());
        assertEquals(85.5, student.getMarks());
    }
	@Test
void testStudentPassed() {

    Student student = new Student(
            102,
            "Anjali",
            "IT",
            "anjali@gmail.com",
            88
    );

    assertTrue(student.getMarks() >= 40);
}
@Test
void testStudentFailed() {

    Student student = new Student(
            103,
            "Ravi",
            "CSE",
            "ravi@gmail.com",
            30
    );

    assertFalse(student.getMarks() >= 40);
}
@Test
void testStudentNotNull() {

    Student student = new Student(
            104,
            "Priya",
            "ECE",
            "priya@gmail.com",
            90
    );

    assertNotNull(student);
}
@Test
void testException() {

    assertThrows(ArithmeticException.class, () -> {
        int result = 10 / 0;
    });
}
}