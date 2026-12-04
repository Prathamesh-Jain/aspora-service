package com.orders.converter;

import com.orders.entity.TempTableEntity;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * JDBC converter: maps the current row of a {@link ResultSet} from {@code `temp-table`} to a {@link TempTableEntity}.
 * Stateless and thread-safe, so a single shared instance is used.
 *
 * @deprecated Not needed with JPA: {@link TempTableEntity} is mapped automatically via
 * {@link com.orders.repository.TempTableRepository}. Scheduled for removal.
 */
@Deprecated(since = "0.0.1", forRemoval = true)
public final class TempTableEntityRowMapper implements RowMapper<TempTableEntity> {

    public static final TempTableEntityRowMapper INSTANCE = new TempTableEntityRowMapper();

    private TempTableEntityRowMapper() {
    }

    @Override
    public TempTableEntity mapRow(ResultSet rs, int rowNum) throws SQLException {
        long id = rs.getLong(TempTableEntity.COLUMN_ID);
        return new TempTableEntity(rs.wasNull() ? null : id);
    }
}
