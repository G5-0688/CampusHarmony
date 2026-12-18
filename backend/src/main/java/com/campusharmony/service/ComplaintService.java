package com.campusharmony.service;

import com.campusharmony.security.Identity;
import org.springframework.http.HttpStatus;
import com.campusharmony.dao.Database;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.Year;
import java.util.*;

@Service
public class ComplaintService {

    public static final Set<String> VALID_CATEGORIES = Set.of(
        "Academic",
        "Attendance",
        "Examination / Marks",
        "Faculty / Teaching",
        "Infrastructure",
        "Administrative",
        "Other"
    );

    public static final Set<String> VALID_STATUSES = Set.of(
        "Open",
        "In Progress",
        "Resolved",
        "Closed"
    );

    private final Database db;

    public ComplaintService(Database db) {
        this.db = db;
    }

    public static class ComplaintSubmissionRequest {
        public String category;
        public String subject;
        public String description;
        public Long relatedOfferingId;
    }

    public static class StatusUpdateRequest {
        public String status;
        public String responseText;
    }

    public static class ResponseRequest {
        public String responseText;
    }


    @Transactional
    public Map<String, Object> submitComplaint(long studentId, Identity user, ComplaintSubmissionRequest req) {
        if (req == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Complaint payload cannot be empty");
        }
        if (req.category == null || !VALID_CATEGORIES.contains(req.category.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid complaint category. Must be one of: " + VALID_CATEGORIES);
        }
        if (req.subject == null || req.subject.trim().length() < 3 || req.subject.trim().length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Subject must be between 3 and 150 characters");
        }
        if (req.description == null || req.description.trim().length() < 10 || req.description.trim().length() > 4000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description must be between 10 and 4000 characters");
        }

        // Validate offering if provided: student MUST be enrolled in it
        if (req.relatedOfferingId != null) {
            List<Map<String, Object>> enrollments = db.rows("""
                SELECT id FROM course_enrollments
                WHERE offering_id = ? AND student_id = ? AND status = 'Enrolled'
                """, req.relatedOfferingId, studentId);
            if (enrollments.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected course offering is not in your active enrolled courses");
            }
        }

        // Generate unique reference number: GRV-YYYY-XXXXXX
        String ref = generateUniqueReference();

        long complaintId = db.insert("""
                INSERT INTO complaints(reference_number, student_id, category, subject, description, related_offering_id, status)
                VALUES (?, ?, ?, ?, ?, ?, 'Open')
                """, ref, studentId, req.category.trim(), req.subject.trim(), req.description.trim(), req.relatedOfferingId);

        db.update("""
            INSERT INTO complaint_activity (complaint_id, actor_login, actor_name, actor_role, action, new_status, response_text)
            VALUES (?, ?, ?, 'student', 'CREATED', 'Open', 'Grievance submitted by student.')
            """, complaintId, user.getLogin(), user.getName());

        return Map.of(
            "id", complaintId,
            "referenceNumber", ref,
            "status", "Open",
            "category", req.category.trim(),
            "subject", req.subject.trim()
        );
    }

    public List<Map<String, Object>> getMyComplaints(long studentId, String status, String search) {
        StringBuilder sql = new StringBuilder("SELECT * FROM v_student_complaints WHERE student_id = ?");
        List<Object> params = new ArrayList<>();
        params.add(studentId);

        if (status != null && !status.isBlank() && !status.equalsIgnoreCase("ALL")) {
            sql.append(" AND status = ?");
            params.add(status.trim());
        }

        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(reference_number) LIKE ? OR LOWER(subject) LIKE ? OR LOWER(category) LIKE ?)");
            String term = "%" + search.trim().toLowerCase() + "%";
            Collections.addAll(params, term, term, term);
        }

        sql.append(" ORDER BY created_at DESC");
        return db.rows(sql.toString(), params.toArray());
    }

    public List<Map<String, Object>> getMyEnrolledCourses(long studentId) {
        return db.rows("""
            SELECT o.id AS offering_id, c.code AS course_code, c.name AS course_name, sec.name AS section_name
            FROM course_enrollments e
            JOIN course_offerings o ON o.id = e.offering_id
            JOIN courses c ON c.code = o.course_code
            JOIN sections sec ON sec.id = o.section_id
            WHERE e.student_id = ? AND e.status = 'Enrolled'
            ORDER BY c.code
            """, studentId);
    }


    public Map<String, Object> getComplaintDetails(long complaintId, Identity user) {
        List<Map<String, Object>> complaints = db.rows("SELECT * FROM v_student_complaints WHERE id = ?", complaintId);
        if (complaints.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Complaint not found");
        }

        Map<String, Object> complaint = complaints.get(0);

        // Privacy & Ownership verification
        if ("student".equalsIgnoreCase(user.getRole())) {
            Long ownerStudentId = ((Number) complaint.get("student_id")).longValue();
            if (user.getStudentId() == null || !user.getStudentId().equals(ownerStudentId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to view this complaint");
            }
        } else if (!"admin".equalsIgnoreCase(user.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the complaint owner or administrators can view complaint details");
        }

        List<Map<String, Object>> activities = db.rows("""
            SELECT id, action, actor_name, actor_role, previous_status, new_status, response_text, created_at
            FROM complaint_activity
            WHERE complaint_id = ?
            ORDER BY created_at ASC, id ASC
            """, complaintId);

        complaint.put("activities", activities);
        return complaint;
    }


    public List<Map<String, Object>> getAdminComplaints(String status, String category, String search, LocalDate fromDate, LocalDate toDate) {
        StringBuilder sql = new StringBuilder("SELECT * FROM v_student_complaints WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (status != null && !status.isBlank() && !status.equalsIgnoreCase("ALL")) {
            sql.append(" AND status = ?");
            params.add(status.trim());
        }

        if (category != null && !category.isBlank() && !category.equalsIgnoreCase("ALL")) {
            sql.append(" AND category = ?");
            params.add(category.trim());
        }

        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(reference_number) LIKE ? OR LOWER(student_roll) LIKE ? OR LOWER(student_name) LIKE ? OR LOWER(subject) LIKE ?)");
            String term = "%" + search.trim().toLowerCase() + "%";
            Collections.addAll(params, term, term, term, term);
        }

        if (fromDate != null) {
            sql.append(" AND DATE(created_at) >= ?");
            params.add(fromDate);
        }

        if (toDate != null) {
            sql.append(" AND DATE(created_at) <= ?");
            params.add(toDate);
        }

        sql.append(" ORDER BY created_at DESC");
        return db.rows(sql.toString(), params.toArray());
    }

    public Map<String, Object> getAdminComplaintStats() {
        Map<String, Integer> counts = new HashMap<>();
        int total = 0;
        for (Map<String, Object> row : db.rows("SELECT status, COUNT(*) AS n FROM complaints GROUP BY status")) {
            int count = ((Number) row.get("n")).intValue();
            counts.put((String) row.get("status"), count);
            total += count;
        }

        List<Map<String, Object>> categoryList = db.rows("SELECT category, COUNT(*) AS cnt FROM complaints GROUP BY category");
        Map<String, Integer> byCategory = new LinkedHashMap<>();
        for (String cat : VALID_CATEGORIES) {
            byCategory.put(cat, 0);
        }
        for (Map<String, Object> row : categoryList) {
            byCategory.put((String) row.get("category"), ((Number) row.get("cnt")).intValue());
        }

        List<Map<String, Object>> recent = db.rows("SELECT * FROM v_student_complaints ORDER BY created_at DESC LIMIT 5");

        return Map.of(
            "total", total,
            "open", counts.getOrDefault("Open", 0),
            "inProgress", counts.getOrDefault("In Progress", 0),
            "resolved", counts.getOrDefault("Resolved", 0),
            "closed", counts.getOrDefault("Closed", 0),
            "byCategory", byCategory,
            "recent", recent
        );
    }

    @Transactional
    public void updateStatus(long complaintId, StatusUpdateRequest req, Identity adminUser) {
        if (req == null || req.status == null || !VALID_STATUSES.contains(req.status.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status. Must be one of: " + VALID_STATUSES);
        }

        Map<String, Object> complaint = lockComplaint(complaintId);
        String oldStatus = (String) complaint.get("status");
        String newStatus = req.status.trim();

        Object resolvedAt = null;
        if ("Resolved".equalsIgnoreCase(newStatus)) {
            resolvedAt = new Timestamp(System.currentTimeMillis());
        } else if (!"Open".equalsIgnoreCase(newStatus)) {
            resolvedAt = complaint.get("resolved_at");
        }

        db.update("""
            UPDATE complaints
            SET status = ?, resolved_at = ?, updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """, newStatus, resolvedAt, complaintId);

        String action = "STATUS_CHANGE";
        if ("Resolved".equalsIgnoreCase(newStatus)) {
            action = "RESOLVED";
        } else if ("Closed".equalsIgnoreCase(newStatus)) {
            action = "CLOSED";
        }

        String note = (req.responseText != null && !req.responseText.trim().isEmpty())
            ? req.responseText.trim()
            : "Status updated from " + oldStatus + " to " + newStatus;

        db.update("""
            INSERT INTO complaint_activity (complaint_id, actor_login, actor_name, actor_role, action, previous_status, new_status, response_text)
            VALUES (?, ?, ?, 'admin', ?, ?, ?, ?)
            """, complaintId, adminUser.getLogin(), adminUser.getName(), action, oldStatus, newStatus, note);
    }

    @Transactional
    public void addAdminResponse(long complaintId, ResponseRequest req, Identity adminUser) {
        if (req == null || req.responseText == null || req.responseText.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Response text cannot be empty");
        }

        lockComplaint(complaintId);

        db.update("UPDATE complaints SET updated_at = CURRENT_TIMESTAMP WHERE id = ?", complaintId);

        db.update("""
            INSERT INTO complaint_activity (complaint_id, actor_login, actor_name, actor_role, action, response_text)
            VALUES (?, ?, ?, 'admin', 'RESPONSE_ADDED', ?)
            """, complaintId, adminUser.getLogin(), adminUser.getName(), req.responseText.trim());
    }


    private Map<String, Object> lockComplaint(long id) {
        List<Map<String, Object>> rows = db.rows("SELECT * FROM complaints WHERE id = ? FOR UPDATE", id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Complaint not found");
        }
        return rows.get(0);
    }

    private String generateUniqueReference() {
        int year = Year.now().getValue();
        for (int i = 0; i < 15; i++) {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
            String candidate = "GRV-" + year + "-" + suffix;
            int count = db.count("SELECT COUNT(*) FROM complaints WHERE reference_number = ?", candidate);
            if (count == 0) {
                return candidate;
            }
        }
        return "GRV-" + year + "-" + System.currentTimeMillis();
    }
}
