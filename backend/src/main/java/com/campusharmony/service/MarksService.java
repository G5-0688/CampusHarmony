package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.dto.*;
import com.campusharmony.entity.Marks;
import com.campusharmony.entity.StudentMark;
import com.campusharmony.exception.BadRequestException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MarksService {
    private final Database db;

    public MarksService(Database db) {
        this.db = db;
    }

    private Marks readMarks(ResultSet row) throws SQLException {
        Marks marks = new Marks(row.getLong("student_id"));
        marks.setId(row.getLong("id"));
        marks.setMathematics(row.getObject("mathematics", Integer.class));
        marks.setPhysics(row.getObject("physics", Integer.class));
        marks.setChemistry(row.getObject("chemistry", Integer.class));
        marks.setEnglish(row.getObject("english", Integer.class));
        marks.setComputerScience(row.getObject("computer_science", Integer.class));
        marks.setUpdatedAt(row.getObject("updated_at", LocalDateTime.class));
        return marks;
    }

    @Transactional
    public List<Marks> getMarks(String teacherId) {
        String teacher = teacherId == null || teacherId.isBlank() ? null : teacherId.trim();
        db.update("""
                INSERT INTO marks(student_id)
                SELECT s.id FROM students s LEFT JOIN marks m ON m.student_id = s.id
                WHERE s.teacher_id <=> ? AND m.id IS NULL
                """, teacher);
        return db.select("""
                SELECT m.* FROM marks m JOIN students s ON s.id = m.student_id
                WHERE s.teacher_id <=> ? ORDER BY s.id
                """, this::readMarks, teacher);
    }

    @Transactional
    public ApiResponse<Integer> saveMarks(SaveMarksRequest request) {
        if (request.getEntries() == null || request.getEntries().isEmpty()) {
            return new ApiResponse<>(true, "No entries provided to save.");
        }
        String subject = request.getSubjectKey();
        if (subject == null || subject.isBlank()) {
            throw new BadRequestException("Subject key is required to save marks.");
        }

        int count = 0;
        for (SubjectMarkEntry entry : request.getEntries()) {
            if (entry.getStudentId() == null || entry.getValue() == null) {
                continue;
            }
            int score = entry.getValue();
            if (score < 0 || score > 100) {
                throw new BadRequestException("Marks must be an integer between 0 and 100.");
            }
            saveSubject(entry.getStudentId(), subject, score);
            count++;
        }
        String activity = subject + " marks saved for " + count + (count > 1 ? " students" : " student");
        db.update("INSERT INTO activities(text, type, teacher_id) VALUES (?, 'marks', ?)", activity, request.getTeacherId());
        return ApiResponse.success("Marks saved successfully", count);
    }

    private void saveSubject(long studentId, String subject, int score) {
        List<Marks> saved = db.select("SELECT * FROM marks WHERE student_id = ? FOR UPDATE", this::readMarks, studentId);
        Marks marks = saved.isEmpty() ? new Marks(studentId) : saved.get(0);
        marks.setScoreBySubject(subject, score);
        if (marks.getScoreBySubject(subject) == null) {
            throw new BadRequestException("Unknown subject");
        }
        if (saved.isEmpty()) {
            db.update("INSERT INTO marks(student_id) VALUES (?)", studentId);
        }
        db.update("""
                UPDATE marks SET mathematics = ?, physics = ?, chemistry = ?, english = ?, computer_science = ?
                WHERE student_id = ?
                """, marks.getMathematics(), marks.getPhysics(), marks.getChemistry(), marks.getEnglish(),
                marks.getComputerScience(), studentId);
    }

    private StudentMark readEvaluation(ResultSet row) throws SQLException {
        StudentMark mark = new StudentMark(row.getLong("student_id"), row.getString("subject_key"),
                row.getInt("academic_period_id"), row.getInt("semester"), row.getString("exam_type"),
                row.getBigDecimal("marks_obtained"), row.getBigDecimal("max_marks"));
        mark.setId(row.getLong("id"));
        mark.setGrade(row.getString("grade"));
        mark.setRemarks(row.getString("remarks"));
        mark.setUpdatedAt(row.getObject("updated_at", LocalDateTime.class));
        return mark;
    }

    public List<StudentMark> getEvaluations(Long studentId) {
        if (studentId == null) {
            return db.select("SELECT * FROM student_marks", this::readEvaluation);
        }
        return db.select("SELECT * FROM student_marks WHERE student_id = ?", this::readEvaluation, studentId);
    }

    @Transactional
    public StudentMark saveEvaluation(StudentMark mark) {
        Long id = mark.getId();
        if (id == null) {
            id = db.insert("""
                    INSERT INTO student_marks(student_id, subject_key, academic_period_id, semester,
                        exam_type, marks_obtained, max_marks, grade, remarks) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, mark.getStudentId(), mark.getSubjectKey(), mark.getAcademicPeriodId(), mark.getSemester(),
                    mark.getExamType(), mark.getMarksObtained(), mark.getMaxMarks(), mark.getGrade(), mark.getRemarks());
        } else {
            db.update("""
                    UPDATE student_marks SET student_id = ?, subject_key = ?, academic_period_id = ?, semester = ?,
                        exam_type = ?, marks_obtained = ?, max_marks = ?, grade = ?, remarks = ? WHERE id = ?
                    """, mark.getStudentId(), mark.getSubjectKey(), mark.getAcademicPeriodId(), mark.getSemester(),
                    mark.getExamType(), mark.getMarksObtained(), mark.getMaxMarks(), mark.getGrade(), mark.getRemarks(), id);
        }
        List<StudentMark> saved = db.select("SELECT * FROM student_marks WHERE id = ?", this::readEvaluation, id);
        if (saved.isEmpty()) {
            throw new BadRequestException("Unknown evaluation");
        }
        return saved.get(0);
    }
}
