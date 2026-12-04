package com.orders.service;

import com.orders.entity.TempTableEntity;
import com.orders.repository.TempTableRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class TestMysqlService {

    private final TempTableRepository tempTableRepository;

    public TestMysqlService(TempTableRepository tempTableRepository) {
        this.tempTableRepository = tempTableRepository;
    }

    /** Inserts a new row and returns it with its generated id. */
    @Transactional
    public TempTableEntity addRow() {
        return tempTableRepository.save(new TempTableEntity());
    }

    /** Returns the row with the highest id, or empty if the table has no rows. */
    @Transactional(readOnly = true)
    public Optional<TempTableEntity> getLatest() {
        return tempTableRepository.findTopByOrderByIdDesc();
    }
}
