package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.dao.StudentDao;
import com.campusharmony.dto.StudentRequest;
import com.campusharmony.entity.Student;
import com.campusharmony.exception.BadRequestException;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentService {
    private final Database db;
    private final StudentDao students;

    public StudentService(Database db, StudentDao students) {
        this.db = db;
        this.students = students;
    }

    public List<Student> getStudents(String teacherId, String department, Integer semester, String search) {
        List<Student> result = new ArrayList<>();
        String word = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        for (Student student : students.findAll(teacherId)) {
            if (department != null && !department.isBlank() && !department.equalsIgnoreCase(student.getDepartment())) {
                continue;
            }
            if (semester != null && !semester.equals(student.getSemester())) {
                continue;
            }
            if (word.isEmpty() || matches(student, word)) {
                result.add(student);
            }
        }
        return result;
    }

    private boolean matches(Student student, String word) {
        return student.getName().toLowerCase(Locale.ROOT).contains(word)
                || student.getRoll().toLowerCase(Locale.ROOT).contains(word)
                || student.getEmail().toLowerCase(Locale.ROOT).contains(word)
                || student.getDepartment().toLowerCase(Locale.ROOT).contains(word);
    }

    public Student getStudentById(Long id) {
        return students.findById(id);
    }

    @Transactional
    public Student updateStudent(Long id, StudentRequest input) {
        Student student = students.findById(id);
        String name = input.getName().trim();
        String department = input.getDepartment().trim();
        db.update("""
                UPDATE students SET name = ?, department = ?,
                    department_id = COALESCE((SELECT id FROM departments WHERE name = ?), department_id),
                    semester = ?, email = ?, phone = ?, status = COALESCE(?, status),
                    gender = COALESCE(?, gender), address = COALESCE(?, address)
                WHERE id = ?
                """, name, department, department, input.getSemester(), input.getEmail().trim().toLowerCase(Locale.ROOT),
                input.getPhone().trim(), input.getStatus(), input.getGender(), input.getAddress(), id);
        db.update("INSERT INTO activities(text, type, teacher_id) VALUES (?, 'edit', ?)",
                name + "'s profile details updated", student.getTeacherId());
        return students.findById(id);
    }

    @Transactional
    public void deleteStudent(Long id) {
        Student student = students.findById(id);
        if (db.count("SELECT COUNT(*) FROM attendance_records WHERE student_id = ?", id) > 0) {
            throw new BadRequestException("Archive this student's attendance history before deleting the student.");
        }
        db.update("DELETE FROM attendance WHERE student_id = ?", id);
        db.update("DELETE FROM marks WHERE student_id = ?", id);
        db.update("INSERT INTO activities(text, type, teacher_id) VALUES (?, 'notice', ?)",
                student.getName() + " was removed from the class list", student.getTeacherId());
        db.update("DELETE FROM students WHERE id = ?", id);
    }

    public List<String> getDepartments() {
        return db.select("SELECT name FROM departments", row -> row.getString("name"));
    }
}
