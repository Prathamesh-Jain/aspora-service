package com.orders.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

class TempTableEntityTest {

    @Test
    void isJpaEntityMappedToTempTable() {
        assertThat(TempTableEntity.class.isAnnotationPresent(Entity.class)).isTrue();
        assertThat(TempTableEntity.class.getAnnotation(Table.class).name()).isEqualTo("`temp-table`");
    }

    @Test
    void idIsAutoIncrementPrimaryKey() throws Exception {
        Field id = TempTableEntity.class.getDeclaredField("id");
        assertThat(id.isAnnotationPresent(Id.class)).isTrue();
        assertThat(id.getAnnotation(GeneratedValue.class).strategy()).isEqualTo(GenerationType.IDENTITY);
        assertThat(id.getAnnotation(Column.class).name()).isEqualTo("id");
    }

    @Test
    void equalityIsBasedOnId() {
        assertThat(new TempTableEntity(1L)).isEqualTo(new TempTableEntity(1L)).isNotEqualTo(new TempTableEntity(2L));
        assertThat(new TempTableEntity()).isNotEqualTo(new TempTableEntity());
    }
}
