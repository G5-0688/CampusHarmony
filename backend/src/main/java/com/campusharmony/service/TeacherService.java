package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.entity.Teacher;
import com.campusharmony.exception.ResourceNotFoundException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherService {
    private final Database db;

    public TeacherService(Database db) {
        this.db = db;
    }

    private Teacher readTeacher(ResultSet row) throws SQLException {
        Teacher teacher = new Teacher(row.getString("id"), row.getString("name"),
                row.getString("subject"), row.getString("workspace"));
        teacher.setDepartmentId(row.getInt("department_id"));
        teacher.setCreatedAt(row.getObject("created_at", LocalDateTime.class));
        return teacher;
    }

    public List<Teacher> getAllTeachers() {
        return db.select("SELECT * FROM teachers", this::readTeacher);
    }

    public Teacher getTeacherById(String id) {
        List<Teacher> teachers = db.select("SELECT * FROM teachers WHERE id = ?", this::readTeacher, id);
        if (teachers.isEmpty()) {
            throw new ResourceNotFoundException("Teacher", "id", id);
        }
        return teachers.get(0);
    }

    @Transactional
    public Teacher updateTeacher(String id, Teacher teacher) {
        getTeacherById(id);
        db.update("""
                UPDATE teachers SET name = COALESCE(?, name), department_id = COALESCE(?, department_id),
                    subject = COALESCE(?, subject) WHERE id = ?
                """, teacher.getName(), teacher.getDepartmentId(), teacher.getSubject(), id);
        return getTeacherById(id);
    }

    public void deleteTeacher(String id) {
        if (db.update("DELETE FROM teachers WHERE id = ?", id) == 0) {
            throw new ResourceNotFoundException("Teacher", "id", id);
        }
    }
}
