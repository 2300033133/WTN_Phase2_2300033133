package student_management;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import student_management.controller.StudentController;
import student_management.exception.StudentExceptionHandler;
import student_management.model.Student;
import student_management.repository.StudentRepository;

class StudentControllerMockMvcTest {

    private final StudentRepository repository = mock(StudentRepository.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new StudentController(repository))
                .setControllerAdvice(new StudentExceptionHandler())
                .build();
    }

    @Test
    void returnsExistingStudent() throws Exception {
        when(repository.findById(1))
                .thenReturn(Optional.of(new Student(1, "Asha", "CSE", "asha@example.com", 80)));
        mvc.perform(get("/students/1")).andExpect(status().isOk());
    }

    @Test
    void returns404ForUnknownStudent() throws Exception {
        when(repository.findById(9)).thenReturn(Optional.empty());
        mvc.perform(get("/students/9")).andExpect(status().isNotFound());
    }

    @Test
    void rejectsOutOfRangeMarks() throws Exception {
        mvc.perform(get("/students/marks/150")).andExpect(status().isBadRequest());
    }
}
