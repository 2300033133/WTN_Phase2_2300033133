package com.wipro.marksservice.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.wipro.marksservice.model.Marks;
import com.wipro.marksservice.repository.MarksRepository;

@Service
public class MarksService {

    private final MarksRepository marksRepository;

    public MarksService(MarksRepository marksRepository) {
        this.marksRepository = marksRepository;
    }

    public List<Marks> getAllMarks() {
        return marksRepository.findAll();
    }

    public Marks createMarks(Marks marks) {
        return marksRepository.save(marks);
    }
}
