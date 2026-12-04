package com.orders.service;

import com.orders.entity.TempTableEntity;
import com.orders.repository.TempTableRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TestMysqlServiceTest {

    private final TempTableRepository repository = mock(TempTableRepository.class);
    private final TestMysqlService service = new TestMysqlService(repository);

    @Test
    void addRowSavesNewEntityAndReturnsIt() {
        when(repository.save(any(TempTableEntity.class))).thenReturn(new TempTableEntity(7L));

        assertThat(service.addRow().getId()).isEqualTo(7L);
    }

    @Test
    void getLatestDelegatesToRepository() {
        when(repository.findTopByOrderByIdDesc()).thenReturn(Optional.of(new TempTableEntity(42L)));

        assertThat(service.getLatest()).contains(new TempTableEntity(42L));
    }

    @Test
    void getLatestIsEmptyWhenTableHasNoRows() {
        when(repository.findTopByOrderByIdDesc()).thenReturn(Optional.empty());

        assertThat(service.getLatest()).isEmpty();
    }
}
