package com.campusharmony.controller;

import com.campusharmony.dto.AcademicRequests.*;
import com.campusharmony.security.Access;
import com.campusharmony.security.Identity;
import com.campusharmony.service.AcademicService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AcademicController {
    private final AcademicService academics;

    public AcademicController(AcademicService academics) {
        this.academics = academics;
    }

    @GetMapping("/academic/catalog")
    @Access("admin")
    public Map<String, Object> catalog() {
        return academics.catalog();
    }

    @PostMapping("/academic/sections")
    @Access("admin")
    public void createSection(@Valid @RequestBody Section section) {
        academics.createSection(section);
    }

    @PostMapping({"/academic/teachers", "/teachers", "/auth/register-teacher"})
    @Access("admin")
    public void createTeacher(@Valid @RequestBody Faculty teacher) {
        academics.createTeacher(teacher);
    }

    @PostMapping("/academic/offerings")
    @Access("admin")
    public void assign(@Valid @RequestBody Offering offering) {
        academics.assign(offering);
    }

    @GetMapping("/academic/offerings")
    @Access({"admin", "teacher"})
    public List<Map<String, Object>> offerings(@SessionAttribute Identity user) {
        return academics.offerings(user);
    }

    @PostMapping({"/academic/students", "/students", "/auth/register-student"})
    @Access({"teacher", "admin"})
    public void register(@Valid @RequestBody Registration student, @SessionAttribute Identity user) {
        academics.register(student, user);
    }

    @PostMapping("/academic/lectures")
    @Access({"admin", "teacher"})
    public void schedule(@Valid @RequestBody Lecture lecture, @SessionAttribute Identity user) {
        academics.schedule(lecture, user);
    }

    @GetMapping("/academic/lectures")
    @Access("teacher")
    public List<Map<String, Object>> lectures(@RequestParam long offeringId, @RequestParam LocalDate date,
                                               @SessionAttribute Identity user) {
        return academics.lectures(offeringId, date, user);
    }

    @GetMapping("/academic/lectures/{id}/roster")
    @Access("teacher")
    public List<Map<String, Object>> roster(@PathVariable long id, @SessionAttribute Identity user) {
        return academics.roster(id, user);
    }

    @PostMapping("/academic/lectures/{id}/attendance")
    @Access("teacher")
    public void submit(@PathVariable long id, @Valid @RequestBody Submission data, @SessionAttribute Identity user) {
        academics.saveAttendance(id, data.records, user, false);
    }

    @PutMapping("/academic/lectures/{id}/attendance")
    @Access("teacher")
    public void correctAttendance(@PathVariable long id, @Valid @RequestBody Submission data, @SessionAttribute Identity user) {
        academics.saveAttendance(id, data.records, user, true);
    }

    @GetMapping("/academic/my-attendance")
    @Access("student")
    public List<Map<String, Object>> myAttendance(@SessionAttribute Identity user) {
        return academics.myAttendance(user.getStudentId());
    }
}
