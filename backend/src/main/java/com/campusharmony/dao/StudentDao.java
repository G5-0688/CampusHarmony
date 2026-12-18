package com.campusharmony.dao;

import com.campusharmony.entity.Student;
import com.campusharmony.exception.ResourceNotFoundException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class StudentDao {
    private final Database db;
    private static final String STUDENTS = """
            SELECT s.*, a.total_days, a.present_days
            FROM students s LEFT JOIN attendance a ON a.student_id = s.id
            """;

    public StudentDao(Database db) {
        this.db = db;
    }

    // Use one join for the whole class instead of fetching attendance for every student.
    public List<Student> findAll(String teacherId) {
        if (teacherId == null || teacherId.isBlank()) {
            return db.select(STUDENTS, this::readStudent);
        }
        return db.select(STUDENTS + " WHERE s.teacher_id = ?", this::readStudent, teacherId.trim());
    }

    public Student findById(long id) {
        List<Student> students = db.select(STUDENTS + " WHERE s.id = ?", this::readStudent, id);
        if (students.isEmpty()) {
            throw new ResourceNotFoundException("Student", "id", id);
        }
        return students.get(0);
    }

    private Student readStudent(ResultSet row) throws SQLException {
        Student student = new Student();
        student.setId(row.getLong("id"));
        student.setRoll(row.getString("roll"));
        student.setName(row.getString("name"));
        student.setDepartmentId(row.getInt("department_id"));
        student.setDepartment(row.getString("department"));
        student.setSemester(row.getInt("semester"));
        student.setEmail(row.getString("email"));
        student.setPhone(row.getString("phone"));
        student.setGender(row.getString("gender"));
        student.setAddress(row.getString("address"));
        student.setStatus(row.getString("status"));
        student.setTeacherId(row.getString("teacher_id"));
        student.setCreatedAt(row.getObject("created_at", LocalDateTime.class));
        student.setUpdatedAt(row.getObject("updated_at", LocalDateTime.class));

        int total = row.getInt("total_days");
        if (total > 0) {
            int present = row.getInt("present_days");
            student.setAttendance(Math.round(100f * present / total));
        }
        return student;
    }
}
