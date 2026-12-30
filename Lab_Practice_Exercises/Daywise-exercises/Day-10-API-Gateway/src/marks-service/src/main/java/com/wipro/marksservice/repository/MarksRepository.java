package com.wipro.marksservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wipro.marksservice.model.Marks;

public interface MarksRepository extends JpaRepository<Marks, Integer> {
}
