package com.campusharmony.demo;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A simulation with sample data. Real attendance is recorded by AcademicService. */
public class AttendanceProcessingDemo {
    public static class BatchSummary {
        private int totalPresent;
        private int totalAbsent;
        private long executionTimeMs;
        private final List<String> threadExecutionLog = new ArrayList<>();

        // Only one thread can add its results to this summary at a time.
        private synchronized void addBatch(int batch, int present, int absent) {
            totalPresent += present;
            totalAbsent += absent;
            String worker = Thread.currentThread().getName();
            threadExecutionLog.add("Batch #" + batch + " processed by [" + worker + "]: "
                    + present + " Present, " + absent + " Absent");
        }

        public int getTotalBatches() { return threadExecutionLog.size(); }
        public int getTotalRecordsProcessed() { return totalPresent + totalAbsent; }
        public int getTotalPresent() { return totalPresent; }
        public int getTotalAbsent() { return totalAbsent; }
        public long getExecutionTimeMs() { return executionTimeMs; }
        public List<String> getThreadExecutionLog() { return threadExecutionLog; }
    }

    public BatchSummary processAttendanceInParallel(int batchCount, int recordsPerBatch) {
        if (batchCount < 0 || recordsPerBatch < 0 || (long) batchCount * recordsPerBatch > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid batch size");
        }
        long start = System.currentTimeMillis();
        BatchSummary summary = new BatchSummary();
        int workers = Math.min(4, batchCount);
        Thread[] threads = new Thread[workers];

        for (int i = 0; i < workers; i++) {
            int firstBatch = i + 1;
            Runnable task = () -> {
                Random random = new Random();
                // With four workers, the first takes batches 1, 5, 9 and so on.
                for (int batch = firstBatch; batch <= batchCount; batch += workers) {
                    int present = 0;
                    for (int student = 0; student < recordsPerBatch; student++) {
                        if (Thread.currentThread().isInterrupted()) return;
                        if (random.nextInt(100) < 85) present++;
                    }
                    summary.addBatch(batch, present, recordsPerBatch - present);
                }
            };
            threads[i] = new Thread(task, "Teacher-" + firstBatch);
            threads[i].start();
        }

        try {
            for (Thread thread : threads) {
                thread.join();
            }
        } catch (InterruptedException ex) {
            for (Thread thread : threads) {
                thread.interrupt();
            }
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Attendance simulation interrupted", ex);
        }
        summary.executionTimeMs = System.currentTimeMillis() - start;
        return summary;
    }
}
