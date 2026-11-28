package com.example.demo;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
public class Internship {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private String company;
    private String location;

    @Column(unique = true, length = 1000)
    private String url;

    private String status; // NEW, APPLIED, SKIPPED
    private LocalDate foundDate;

    public Internship() {
    }

    public Internship(String title, String company, String location, String url) {
        this.title = title;
        this.company = company;
        this.location = location;
        this.url = url;
        this.status = "NEW";
        this.foundDate = LocalDate.now();
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getCompany() {
        return company;
    }

    public String getLocation() {
        return location;
    }

    public String getUrl() {
        return url;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
