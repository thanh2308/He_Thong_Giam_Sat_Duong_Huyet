package vn.glucocare;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.lang.Nullable;

/** PostgreSQL returns Timestamp for timestamptz; H2 returns OffsetDateTime. */
@Configuration
class DatabaseConfig {
    @Nullable static Object normalize(@Nullable Object value) {
        if (value instanceof Timestamp timestamp) return timestamp.toInstant().atOffset(ZoneOffset.UTC);
        if (value instanceof OffsetDateTime date) return date.withOffsetSameInstant(ZoneOffset.UTC);
        return value;
    }

    @Bean JdbcTemplate jdbcTemplate(DataSource source) {
        return new JdbcTemplate(source) {
            @Override protected RowMapper<Map<String,Object>> getColumnMapRowMapper() {
                return new ColumnMapRowMapper() {
                    @Override @Nullable protected Object getColumnValue(ResultSet result, int column) throws SQLException {
                        return normalize(super.getColumnValue(result, column));
                    }
                };
            }
        };
    }
}
