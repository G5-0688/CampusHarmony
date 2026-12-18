package com.campusharmony.demo;

import com.campusharmony.entity.Student;
import java.util.*;

public class AnalyticsStreamDemo {
    public Map<Boolean, List<Student>> partitionDefaulters(List<Student> students, int threshold) {
        Map<Boolean, List<Student>> groups = new HashMap<>();
        groups.put(true, new ArrayList<>());
        groups.put(false, new ArrayList<>());
        for (Student student : students) {
            Integer percent = student.getAttendance();
            boolean eligible = percent != null && percent >= threshold;
            groups.get(eligible).add(student);
        }
        return groups;
    }

    public Map<String, Long> countStudentsByDepartment(List<Student> students) {
        Map<String, Long> counts = new TreeMap<>();
        for (Student student : students) {
            String department = student.getDepartment();
            if (department != null) {
                counts.put(department, counts.getOrDefault(department, 0L) + 1);
            }
        }
        return counts;
    }

    public Map<String, Double> averageAttendanceByDepartment(List<Student> students) {
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Double> sums = new TreeMap<>();
        for (Student student : students) {
            String department = student.getDepartment();
            if (department == null || student.getAttendance() == null) {
                continue;
            }
            sums.put(department, sums.getOrDefault(department, 0.0) + student.getAttendance());
            counts.put(department, counts.getOrDefault(department, 0) + 1);
        }

        Map<String, Double> averages = new TreeMap<>();
        for (String department : sums.keySet()) {
            averages.put(department, sums.get(department) / counts.get(department));
        }
        return averages;
    }

    public IntSummaryStatistics getAttendanceSummaryStatistics(List<Student> students) {
        IntSummaryStatistics stats = new IntSummaryStatistics();
        for (Student student : students) {
            if (student.getAttendance() != null) {
                stats.accept(student.getAttendance());
            }
        }
        return stats;
    }

    public String extractDistinctEmailDomains(List<Student> students) {
        List<String> domains = students.stream()
                .map(Student::getEmail)
                .filter(email -> email != null && email.contains("@"))
                .map(email -> email.substring(email.indexOf("@") + 1))
                .distinct()
                .sorted()
                .toList();
        return String.join(", ", domains);
    }
}
