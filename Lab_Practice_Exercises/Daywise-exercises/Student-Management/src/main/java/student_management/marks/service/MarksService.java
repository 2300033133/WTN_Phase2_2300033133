package student_management.marks.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import student_management.marks.Marks;
import student_management.marks.repository.MarksRepository;

@Service
public class MarksService {

    private final MarksRepository marksRepository;

    public MarksService(MarksRepository marksRepository) {
        this.marksRepository = marksRepository;
    }

    public List<Marks> getAllMarks() {
        return marksRepository.findAll();
    }

    public Optional<Marks> getMarkById(Integer id) {
        return marksRepository.findById(id);
    }

    public Marks saveMark(Marks marks) {
        return marksRepository.save(marks);
    }

    public void deleteMark(Integer id) {
        marksRepository.deleteById(id);
    }

    public boolean markExists(Integer id) {
        return marksRepository.existsById(id);
    }
}
