package com.spring.springrestwithai.feature.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanupJobTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenCleanupJob job;

    @Test
    @DisplayName("deletes tokens that expired before the current instant")
    void deleteExpiredTokens_called_deletesWithCurrentInstant() {
        when(refreshTokenRepository.deleteExpired(any(Instant.class))).thenReturn(3);
        Instant before = Instant.now();

        job.deleteExpiredTokens();

        ArgumentCaptor<Instant> now = ArgumentCaptor.forClass(Instant.class);
        verify(refreshTokenRepository).deleteExpired(now.capture());
        assertTrue(!now.getValue().isBefore(before)
                && now.getValue().isBefore(before.plus(Duration.ofSeconds(5))));
    }
}
