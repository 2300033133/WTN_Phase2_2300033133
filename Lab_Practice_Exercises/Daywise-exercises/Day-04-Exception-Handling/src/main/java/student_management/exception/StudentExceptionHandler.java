package student_management.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class StudentExceptionHandler {

    @ExceptionHandler(StudentNotFoundException.class)
    public ResponseEntity<Map<String, String>> notFound(StudentNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex);
    }

    @ExceptionHandler(DuplicateStudentException.class)
    public ResponseEntity<Map<String, String>> duplicate(DuplicateStudentException ex) {
        return error(HttpStatus.CONFLICT, ex);
    }

    @ExceptionHandler(InvalidMarksException.class)
    public ResponseEntity<Map<String, String>> invalidMarks(InvalidMarksException ex) {
        return error(HttpStatus.BAD_REQUEST, ex);
    }

    private ResponseEntity<Map<String, String>> error(HttpStatus status, RuntimeException ex) {
        return ResponseEntity.status(status).body(Map.of("message", ex.getMessage()));
    }
}
