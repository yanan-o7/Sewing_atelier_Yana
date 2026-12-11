package com.example.atelier.repository;

import com.example.atelier.entity.Pattern;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatternRepository extends JpaRepository<Pattern, Long> {}
