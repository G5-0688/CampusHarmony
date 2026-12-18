package com.campusharmony.controller;

import com.campusharmony.dao.Database;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/academic/catalog")
public class CatalogController {
    private final Database db;

    public CatalogController(Database db) {
        this.db = db;
    }

    public static class Item {
        @NotBlank public String code;
        @NotBlank public String name;
    }

    public static class Term extends Item {
        @NotBlank public String year;
        @NotBlank public String term;
    }

    public static class Course extends Item {
        @Positive public int departmentId;
        @NotBlank public String subject;
        @Min(1) @Max(8) public int semester;
        @Min(1) @Max(10) public int credits;
    }

    @PostMapping("/departments")
    public void department(@Valid @RequestBody Item item) {
        db.update("INSERT INTO departments(code, name) VALUES (?, ?)", item.code, item.name);
    }

    @PostMapping("/subjects")
    public void subject(@Valid @RequestBody Item item) {
        db.update("INSERT INTO subjects(subject_key, label) VALUES (?, ?)", item.code, item.name);
    }

    @PostMapping("/terms")
    public void term(@Valid @RequestBody Term term) {
        db.update("INSERT INTO academic_periods(code, name, academic_year, semester_term) VALUES (?, ?, ?, ?)",
                term.code, term.name, term.year, term.term);
    }

    @PostMapping("/courses")
    public void course(@Valid @RequestBody Course course) {
        db.update("INSERT INTO courses(code, name, department_id, subject_key, semester, credits) VALUES (?, ?, ?, ?, ?, ?)",
                course.code, course.name, course.departmentId, course.subject, course.semester, course.credits);
    }
}
