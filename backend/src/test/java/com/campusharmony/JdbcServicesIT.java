package com.campusharmony;

import com.campusharmony.dao.Database;
import com.campusharmony.dto.*;
import com.campusharmony.entity.*;
import com.campusharmony.exception.BadRequestException;
import com.campusharmony.service.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

/** Run on a disposable MySQL database with database/seed_data_v5.sql loaded. */
@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUS_DISPOSABLE_WORKFLOW", matches = "true")
class JdbcServicesIT {
    @Autowired Database db;
    @Autowired StudentService students;
    @Autowired TeacherService teachers;
    @Autowired CourseService courses;
    @Autowired AttendanceService attendance;
    @Autowired AttendanceSessionService sessions;
    @Autowired MarksService marks;
    @Autowired DashboardService dashboard;
    @Autowired DbmsService reports;

    @Test
    void directorySearchAndEdit() {
        List<Student> results = students.getStudents(null, "Computer Science", 5, "CS-2101");
        assertEquals(1, results.size());
        assertEquals(101L, results.get(0).getId());
        assertTrue(students.getStudents(null, null, null, "' OR 1=1 --").isEmpty());
        StudentRequest edit = new StudentRequest();
        edit.setName("Updated student");
        edit.setDepartment("Information Technology");
        edit.setEmail("changed@example.invalid");
        edit.setPhone("9999999999");
        edit.setSemester(3);
        edit.setGender("Other");
        Student updated = students.updateStudent(101L, edit);
        assertEquals(2, updated.getDepartmentId());
        assertEquals("Updated student", updated.getName());
        assertThrows(BadRequestException.class, () -> students.deleteStudent(101L));
    }

    @Test
    void teacherCourseAndDashboard() {
        Teacher teacher = teachers.getTeacherById("t-1001");
        teacher.setName("Updated teacher");
        assertEquals("Updated teacher", teachers.updateTeacher(teacher.getId(), teacher).getName());
        assertFalse(teachers.getAllTeachers().isEmpty());
        CourseRequest course = new CourseRequest();
        course.setCode("jdbc101");
        course.setTeacherId(teacher.getId());
        course.setName("JDBC practice");
        course.setSemester(5);
        course.setCredits(3);
        assertEquals("JDBC101", courses.addCourse(course).getCode());
        assertTrue(courses.getCourses(teacher.getId()).stream().anyMatch(c -> "JDBC101".equals(c.getCode())));
        assertFalse(courses.getSubjects().isEmpty());
        assertEquals(5, dashboard.getStats(null).size());
        Activity activity = dashboard.logActivity("Test activity", "notice", teacher.getId());
        assertNotNull(activity.getId());
        assertFalse(dashboard.getRecentActivities(teacher.getId()).isEmpty());
        dashboard.deleteActivity(activity.getId());
        assertEquals(0, db.count("SELECT COUNT(*) FROM activities WHERE id = ?", activity.getId()));
    }

    @Test
    void attendanceSummaryUpdates() {
        int total = db.count("SELECT total_days FROM attendance WHERE student_id = ?", 101);
        AttendanceMarkResponse marked = attendance.markAttendance(101L, true);
        assertEquals(total + 1, marked.getAttendance().getTotalDays());
        assertNotNull(marked.getStudent().getAttendance());
        assertFalse(attendance.getAttendance(null).isEmpty());
        assertEquals("SUCCESSFULLY RECONCILED", reports.reconcileStudentAttendance(101L).get("status"));
        assertTrue(reports.reconcileAllAttendance().get("summary").toString().startsWith("Reconciliation Complete"));
    }

    @Test
    void sessionUpdateKeepsOneRecord() {
        AttendanceSession session = new AttendanceSession("CS501", 1, "T-1001", LocalDate.now(), 9, "Lecture", "Practice");
        Long id = sessions.createSession(session).getId();
        assertNotNull(id);
        assertFalse(sessions.getSessionsByCourse("CS501").isEmpty());
        sessions.markSessionAttendance(new SessionAttendanceRequest(id, List.of(new SessionRecordEntry(101L, "Present", null))));
        sessions.markSessionAttendance(new SessionAttendanceRequest(id, List.of(new SessionRecordEntry(101L, "Absent", "Correction"))));
        List<AttendanceRecord> records = sessions.getRecordsBySession(id);
        assertEquals(1, records.size());
        assertEquals("Absent", records.get(0).getStatus());
    }

    @Test
    void scoresAndEvaluations() {
        SaveMarksRequest scores = new SaveMarksRequest(null, "english", List.of(new SubjectMarkEntry(101L, 78)));
        assertEquals(1, marks.saveMarks(scores).getData());
        Marks saved = marks.getMarks(null).stream().filter(m -> m.getStudentId() == 101L).findFirst().orElseThrow();
        assertEquals(78, saved.getEnglish());
        StudentMark evaluation = new StudentMark(101L, "english", 1, 5, "Midterm", new BigDecimal("42"), new BigDecimal("50"));
        StudentMark created = marks.saveEvaluation(evaluation);
        created.setRemarks("Checked");
        assertEquals("Checked", marks.saveEvaluation(created).getRemarks());
        assertTrue(marks.getEvaluations(101L).stream().anyMatch(m -> "Checked".equals(m.getRemarks())));
    }
}
