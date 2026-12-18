package com.campusharmony.config;

import com.campusharmony.dao.Database;
import javax.sql.DataSource;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/** Only the optional demo-fixtures profile loads sample data. */
@Profile("demo-fixtures")
@Component
public class DataSeeder implements CommandLineRunner {
    private final Database db;
    private final DataSource source;

    public DataSeeder(Database db, DataSource source) {
        this.db = db;
        this.source = source;
    }

    @Override
    public void run(String... args) {
        if (db.count("SELECT COUNT(*) FROM teachers") == 0) {
            ResourceDatabasePopulator seed = new ResourceDatabasePopulator(new ClassPathResource("seed-data.sql"));
            seed.setContinueOnError(true);
            seed.execute(source);
        }
        if (db.count("SELECT COUNT(*) FROM subjects") == 0) {
            db.update("""
                    INSERT INTO subjects(subject_key, label) VALUES
                    ('mathematics', 'Mathematics'), ('physics', 'Physics'), ('chemistry', 'Chemistry'),
                    ('english', 'English'), ('computerScience', 'Computer Science')
                    """);
        }
        if (db.count("SELECT COUNT(*) FROM teachers") == 0) {
            db.update("""
                    INSERT INTO teachers(id, name, department_id, subject, workspace)
                    VALUES ('T-1001', 'Dr. Sudha Rao', 1, 'computerScience', 'demo')
                    """);
        }
    }
}
