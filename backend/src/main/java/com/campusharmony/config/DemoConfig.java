package com.campusharmony.config;

import com.campusharmony.demo.*;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// The same four plain Java classes work in the console and through the web API.
@Configuration
public class DemoConfig {
    @Bean
    public JdbcTransactionDemo transactions(DataSource source) {
        return new JdbcTransactionDemo(source);
    }

    @Bean
    public AnalyticsStreamDemo analytics() {
        return new AnalyticsStreamDemo();
    }

    @Bean
    public AttendanceProcessingDemo processing() {
        return new AttendanceProcessingDemo();
    }

    @Bean
    public StudentComparatorDemo sorting() {
        return new StudentComparatorDemo();
    }

    @Bean
    public CsvReportHandler csv() {
        return new CsvReportHandler();
    }
}
