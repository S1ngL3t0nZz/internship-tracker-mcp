package com.example.demo;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InternshipRepository extends JpaRepository<Internship, Long> {
    boolean existsByUrl(String url);
    List<Internship> findByStatusIgnoreCaseOrderByFoundDateDesc(String status);
    List<Internship> findAllByOrderByFoundDateDesc();
}
