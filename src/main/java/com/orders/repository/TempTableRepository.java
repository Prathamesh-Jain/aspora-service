package com.orders.repository;

import com.orders.entity.TempTableEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for the MySQL table {@code `temp-table`}.
 * <p>
 * Inherits save, findById, findAll, count, deleteById, etc. from {@link JpaRepository};
 * add derived query methods here as needed.
 */
@Repository
public interface TempTableRepository extends JpaRepository<TempTableEntity, Long> {

    /** Row with the highest id, or empty if the table has no rows. */
    Optional<TempTableEntity> findTopByOrderByIdDesc();
}
