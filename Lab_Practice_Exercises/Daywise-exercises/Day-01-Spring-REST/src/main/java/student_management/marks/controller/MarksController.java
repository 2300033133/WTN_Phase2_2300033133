package student_management.marks.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import student_management.marks.Marks;
import student_management.marks.service.MarksService;

@RestController
@RequestMapping("/marks")
public class MarksController {

    private final MarksService marksService;

    public MarksController(MarksService marksService) {
        this.marksService = marksService;
    }

    @GetMapping
    public List<Marks> getAllMarks() {
        return marksService.getAllMarks();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Marks> getMarkById(@PathVariable Integer id) {
        return marksService.getMarkById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<Marks> createMark(@Valid @RequestBody Marks marks) {
        Marks savedMarks = marksService.saveMark(marks);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedMarks);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Marks> updateMark(
            @PathVariable Integer id,
            @Valid @RequestBody Marks updatedMarks) {

        return marksService.getMarkById(id)
                .map(marks -> {
                    marks.setStudentId(updatedMarks.getStudentId());
                    marks.setSubject(updatedMarks.getSubject());
                    marks.setScore(updatedMarks.getScore());
                    return ResponseEntity.ok(marksService.saveMark(marks));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMark(@PathVariable Integer id) {
        if (!marksService.markExists(id)) {
            return ResponseEntity.notFound().build();
        }

        marksService.deleteMark(id);
        return ResponseEntity.noContent().build();
    }
}
