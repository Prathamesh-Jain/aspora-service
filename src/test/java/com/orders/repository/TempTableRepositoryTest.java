package com.orders.repository;

import com.orders.entity.TempTableEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the real JPA repository against an in-memory H2 database in MySQL mode.
 * The schema is created from the production {@code db/migration.sql}, so this also checks the migration
 * and the backtick-quoted {@code `temp-table`} name.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:aspora_service;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:db/migration.sql",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.properties.jakarta.persistence.database-product-name=H2",
        "spring.jpa.properties.jakarta.persistence.database-major-version=2",
        "spring.jpa.properties.jakarta.persistence.database-minor-version=0",
        "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=true"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TempTableRepositoryTest {

    @Autowired
    private TempTableRepository repository;

    @Test
    void saveGeneratesAutoIncrementIds() {
        TempTableEntity first = repository.saveAndFlush(new TempTableEntity());
        TempTableEntity second = repository.saveAndFlush(new TempTableEntity());

        assertThat(first.getId()).isNotNull();
        assertThat(second.getId()).isGreaterThan(first.getId());
        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void findTopByOrderByIdDescReturnsHighestId() {
        repository.saveAndFlush(new TempTableEntity());
        repository.saveAndFlush(new TempTableEntity());
        TempTableEntity last = repository.saveAndFlush(new TempTableEntity());

        assertThat(repository.findTopByOrderByIdDesc()).contains(last);
    }

    @Test
    void findTopByOrderByIdDescIsEmptyForEmptyTable() {
        assertThat(repository.findTopByOrderByIdDesc()).isEmpty();
    }

    @Test
    void findByIdReadsSavedRow() {
        TempTableEntity saved = repository.saveAndFlush(new TempTableEntity());

        assertThat(repository.findById(saved.getId())).contains(saved);
    }
}
