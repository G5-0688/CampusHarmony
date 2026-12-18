package com.campusharmony.service;

import com.campusharmony.demo.AttendanceProcessingDemo;
import com.campusharmony.dto.AcademicRequests.Mark;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class CoreJavaTests {
    private Mark mark(long enrollment, String status) {
        Mark mark = new Mark();
        mark.enrollmentId = enrollment;
        mark.status = status;
        return mark;
    }

    @Test
    void matchesAttendanceByIdEvenIfOrderChanges() {
        List<Map<String, Object>> roster = List.of(Map.of("enrollment_id", 11L), Map.of("enrollment_id", 22L));
        List<Mark> marks = List.of(mark(22, "Present"), mark(11, "Absent"));
        Map<Long, String> result = AcademicService.checkRoster(roster, marks);
        assertEquals("Absent", result.get(11L));
        assertEquals("Present", result.get(22L));
    }

    @Test
    void duplicateMissingAndUnknownStudentsAreRejected() {
        List<Map<String, Object>> roster = List.of(Map.of("enrollment_id", 11L), Map.of("enrollment_id", 22L));
        Mark first = mark(11, "Present");
        assertThrows(ResponseStatusException.class, () -> AcademicService.checkRoster(roster, List.of(first, first)));
        assertThrows(ResponseStatusException.class, () -> AcademicService.checkRoster(roster, List.of(first)));
        assertThrows(ResponseStatusException.class, () -> AcademicService.checkRoster(roster, List.of(first, mark(99, "Absent"))));
    }

    @Test
    void requiredClassesAtAndBelowThreshold() {
        assertEquals(0, AttendanceReport.calculateShortfall(0, 0, 75));
        assertEquals(0, AttendanceReport.calculateShortfall(3, 4, 75));
        assertEquals(1, AttendanceReport.calculateShortfall(2, 3, 75));
        assertEquals(5, AttendanceReport.calculateShortfall(1, 3, 75));
        assertEquals(-1, AttendanceReport.calculateShortfall(2, 3, 100));
    }

    @Test
    void workersFinishAllBatchesExactlyOnce() {
        AttendanceProcessingDemo demo = new AttendanceProcessingDemo();
        AttendanceProcessingDemo.BatchSummary result = demo.processAttendanceInParallel(13, 17);
        assertEquals(13, result.getTotalBatches());
        assertEquals(221, result.getTotalRecordsProcessed());
        assertEquals(0, demo.processAttendanceInParallel(0, 10).getTotalRecordsProcessed());
    }
}
