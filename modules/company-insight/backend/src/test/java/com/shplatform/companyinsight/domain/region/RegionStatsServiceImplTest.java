package com.shplatform.companyinsight.domain.region;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class RegionStatsServiceImplTest {

    @Mock
    private JdbcTemplate jdbc;

    @Test
    void refreshDeletesAndInsertsAllLevels() {
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(3);

        RegionStatsServiceImpl service = new RegionStatsServiceImpl(jdbc);
        int total = service.refresh();

        assertThat(total).isEqualTo(9);
        verify(jdbc, times(6)).update(anyString(), any(Object[].class));
    }
}
