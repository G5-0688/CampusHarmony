package com.campusharmony.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class StudentMark {
    private Long id;
    private Long studentId;
    private String subjectKey;
    private Integer academicPeriodId;
    private Integer semester;
    private String examType = "Endterm"; // 'Internal', 'Midterm', 'Endterm'
    private BigDecimal marksObtained;
    private BigDecimal maxMarks = new BigDecimal("100.00");
    private String grade;
    private String remarks;
    private LocalDateTime updatedAt;

    public StudentMark() {
    }

    public StudentMark(Long studentId, String subjectKey, Integer academicPeriodId,
                       Integer semester, String examType, BigDecimal marksObtained, BigDecimal maxMarks) {
        this.studentId = studentId;
        this.subjectKey = subjectKey;
        this.academicPeriodId = academicPeriodId;
        this.semester = semester;
        this.examType = examType != null ? examType : "Endterm";
        this.marksObtained = marksObtained;
        this.maxMarks = maxMarks != null ? maxMarks : new BigDecimal("100.00");
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getSubjectKey() { return subjectKey; }
    public void setSubjectKey(String subjectKey) { this.subjectKey = subjectKey; }

    public Integer getAcademicPeriodId() { return academicPeriodId; }
    public void setAcademicPeriodId(Integer academicPeriodId) { this.academicPeriodId = academicPeriodId; }

    public Integer getSemester() { return semester; }
    public void setSemester(Integer semester) { this.semester = semester; }

    public String getExamType() { return examType; }
    public void setExamType(String examType) { this.examType = examType; }

    public BigDecimal getMarksObtained() { return marksObtained; }
    public void setMarksObtained(BigDecimal marksObtained) { this.marksObtained = marksObtained; }

    public BigDecimal getMaxMarks() { return maxMarks; }
    public void setMaxMarks(BigDecimal maxMarks) { this.maxMarks = maxMarks; }

    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
