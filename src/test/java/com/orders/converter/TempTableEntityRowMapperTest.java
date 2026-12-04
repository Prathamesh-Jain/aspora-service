package com.orders.converter;

import com.orders.entity.TempTableEntity;
import org.junit.jupiter.api.Test;

import java.sql.ResultSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("removal")
class TempTableEntityRowMapperTest {

    @Test
    void mapsIdColumnToEntity() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getLong("id")).thenReturn(42L);
        when(rs.wasNull()).thenReturn(false);

        assertThat(TempTableEntityRowMapper.INSTANCE.mapRow(rs, 0)).isEqualTo(new TempTableEntity(42L));
    }

    @Test
    void mapsSqlNullToNullId() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getLong("id")).thenReturn(0L);
        when(rs.wasNull()).thenReturn(true);

        assertThat(TempTableEntityRowMapper.INSTANCE.mapRow(rs, 0).getId()).isNull();
    }
}
