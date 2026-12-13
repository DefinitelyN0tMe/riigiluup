package com.riigiluup.statistics;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.riigiluup.ingestion.riigikogu.ClientErrorBreakerIgnore;
import com.riigiluup.ingestion.riigikogu.RiigikoguClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class YearWindowsTest {

    private static final LocalDate TERM = LocalDate.of(2023, 4, 10);

    @Test
    void termIsSplitIntoContiguousWindowsOfAtMostOneYear() {
        List<YearWindows.Window> w = YearWindows.of(TERM, LocalDate.of(2026, 12, 13));
        assertThat(w).extracting(YearWindows.Window::from).containsExactly(
                TERM, LocalDate.of(2024, 4, 10), LocalDate.of(2025, 4, 10), LocalDate.of(2026, 4, 10));
        assertThat(w).extracting(YearWindows.Window::to).containsExactly(
                LocalDate.of(2024, 4, 9), LocalDate.of(2025, 4, 9), LocalDate.of(2026, 4, 9),
                LocalDate.of(2026, 12, 13));
        for (int i = 1; i < w.size(); i++) {
            assertThat(w.get(i).from()).isEqualTo(w.get(i - 1).to().plusDays(1));
        }
    }

    @Test
    void shortAndEmptyRanges() {
        assertThat(YearWindows.of(TERM, TERM)).containsExactly(new YearWindows.Window(TERM, TERM));
        assertThat(YearWindows.of(TERM, TERM.minusDays(1))).isEmpty();
        assertThat(YearWindows.of(TERM, TERM.plusYears(1).minusDays(1))).hasSize(1);
    }

    @Test
    void closedWindowsAreFetchedOnceAndTheOpenOneEveryTime() throws Exception {
        ObjectMapper json = new ObjectMapper();
        StatisticsService svc = new StatisticsService(mock(RiigikoguClient.class), mock(ParticipationCacheStore.class));
        List<LocalDate> fetched = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int run = 0; run < 2; run++) {
            Map<String, Integer> sum = svc.sumOverWindows("participation", "m-1", TERM, today, (f, t) -> {
                fetched.add(f);
                try {
                    return json.readTree("{\"sittings\":10,\"participated\":7}");
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }, "sittings", "participated");
            int windows = YearWindows.of(TERM, today).size();
            assertThat(sum).containsEntry("sittings", 10 * windows).containsEntry("participated", 7 * windows);
        }
        int windows = YearWindows.of(TERM, today).size();
        // first run: every window; second run: only the still-open last window
        assertThat(fetched).hasSize(windows + 1);
    }

    @Test
    void aFailingWindowFailsTheWholeSum() {
        StatisticsService svc = new StatisticsService(mock(RiigikoguClient.class), mock(ParticipationCacheStore.class));
        assertThatThrownBy(() -> svc.sumOverWindows("voting", "m-2", TERM, LocalDate.now(), (f, t) -> {
            throw new HttpServerErrorException(HttpStatus.BAD_GATEWAY);
        }, "inFavor")).isInstanceOf(HttpServerErrorException.class);
    }

    @Test
    void breakerIgnoresRejectedRequestsButNotRateLimitsOrOutages() {
        ClientErrorBreakerIgnore p = new ClientErrorBreakerIgnore();
        assertThat(p.test(HttpClientErrorException.create(HttpStatusCode.valueOf(418), "teapot", null, null, null))).isTrue();
        assertThat(p.test(HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "bad", null, null, null))).isTrue();
        assertThat(p.test(HttpClientErrorException.create(HttpStatus.TOO_MANY_REQUESTS, "slow", null, null, null))).isFalse();
        assertThat(p.test(new HttpServerErrorException(HttpStatus.SERVICE_UNAVAILABLE))).isFalse();
        assertThat(p.test(new java.io.IOException("timeout"))).isFalse();
    }
}
