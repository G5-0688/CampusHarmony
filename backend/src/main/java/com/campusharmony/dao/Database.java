package com.campusharmony.dao;

import java.sql.*;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.stereotype.Component;

/** Shared JDBC code. A query reads rows, an update returns a count, an insert returns a new ID. */
@Component
public class Database {
    private final DataSource source;

    public Database(DataSource source) {
        // All calls in one @Transactional method must use the same connection.
        this.source = new TransactionAwareDataSourceProxy(source);
    }

    public Connection openConnection() throws SQLException {
        return source.getConnection();
    }

    public interface RowReader<T> {
        T read(ResultSet row) throws SQLException;
    }

    private void bind(PreparedStatement statement, Object[] values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]); // JDBC positions start at 1
        }
    }

    public <T> List<T> select(String sql, RowReader<T> reader, Object... values) {
        List<T> result = new ArrayList<>();
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(reader.read(rows));
                }
            }
            return result;
        } catch (SQLException ex) {
            throw new DatabaseException(ex);
        }
    }

    // Reports use the SQL column labels as JSON keys, including columns with null values.
    public List<Map<String, Object>> rows(String sql, Object... values) {
        return select(sql, this::readRow, values);
    }

    private Map<String, Object> readRow(ResultSet row) throws SQLException {
        Map<String, Object> fields = new LinkedHashMap<>();
        ResultSetMetaData columns = row.getMetaData();
        for (int i = 1; i <= columns.getColumnCount(); i++) {
            fields.putIfAbsent(columns.getColumnLabel(i), row.getObject(i));
        }
        return fields;
    }

    public int count(String sql, Object... values) {
        return select(sql, row -> row.getInt(1), values).get(0);
    }

    public int update(String sql, Object... values) {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            return statement.executeUpdate();
        } catch (SQLException ex) {
            throw new DatabaseException(ex);
        }
    }

    public long insert(String sql, Object... values) {
        try (Connection connection = openConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, values);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("The insert did not return an ID");
            }
        } catch (SQLException ex) {
            throw new DatabaseException(ex);
        }
    }
}
