package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.dto.CourseRequest;
import com.campusharmony.entity.Course;
import com.campusharmony.entity.Subject;
import com.campusharmony.exception.BadRequestException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseService {
    private final Database db;

    public CourseService(Database db) {
        this.db = db;
    }

    public List<Course> getCourses(String teacherId) {
        String teacher = teacherId == null || teacherId.isBlank() ? null : teacherId.trim();
        return db.select("""
                SELECT c.*, (SELECT COUNT(*) FROM students s
                             WHERE s.semester = c.semester AND (? IS NULL OR s.teacher_id = ?)) AS total
                FROM courses c WHERE ? IS NULL OR c.teacher_id = ?
                """, this::readCourse, teacher, teacher, teacher, teacher);
    }

    private Course readCourse(ResultSet row) throws SQLException {
        Course course = new Course(row.getString("code"), row.getString("name"), row.getString("faculty"),
                row.getInt("credits"), row.getInt("semester"), row.getString("status"), row.getString("teacher_id"));
        course.setDepartmentId(row.getInt("department_id"));
        course.setSubjectKey(row.getString("subject_key"));
        course.setCreatedAt(row.getObject("created_at", LocalDateTime.class));
        course.setTotalStudents(row.getObject("total", Integer.class));
        return course;
    }

    @Transactional
    public Course addCourse(CourseRequest request) {
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        String name = request.getName().trim();
        if (db.count("SELECT COUNT(*) FROM courses WHERE code = ?", code) > 0) {
            throw new BadRequestException("Course code " + code + " already exists.");
        }
        String faculty = request.getFaculty() == null ? "Faculty" : request.getFaculty().trim();
        String status = request.getStatus() == null ? "Upcoming" : request.getStatus();
        db.update("""
                INSERT INTO courses(code, name, faculty, credits, semester, status, teacher_id, department_id, subject_key)
                VALUES (?, ?, ?, ?, ?, ?, ?, 1, 'computerScience')
                """, code, name, faculty, request.getCredits(), request.getSemester(), status, request.getTeacherId());
        db.update("INSERT INTO activities(text, type, teacher_id) VALUES (?, 'course', ?)",
                "Course added: " + name, request.getTeacherId());
        return db.select("SELECT c.*, NULL AS total FROM courses c WHERE code = ?", this::readCourse, code).get(0);
    }

    public List<Subject> getSubjects() {
        return db.select("SELECT subject_key, label FROM subjects",
                row -> new Subject(row.getString("subject_key"), row.getString("label")));
    }
}
