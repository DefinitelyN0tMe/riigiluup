package com.riigiluup.statistics;

import com.fasterxml.jackson.databind.JsonNode;
import com.riigiluup.common.CacheConfig;
import com.riigiluup.ingestion.riigikogu.RiigikoguClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

@Slf4j
@Service
@RequiredArgsConstructor
public class StatisticsService {

    /** Start of the current (XV) Riigikogu term — default period for aggregate metrics. */
    public static final LocalDate TERM_START = LocalDate.of(2023, 4, 10);

    private final RiigikoguClient client;
    private final ParticipationCacheStore cacheStore;

    /**
     * Past year windows (see {@link YearWindows}) don't change, so each is fetched once per JVM.
     * Bounded by members x windows x 2 endpoints (~1k small JSON nodes).
     */
    private final Map<String, JsonNode> closedWindows = new ConcurrentHashMap<>();

    /** A window ending this many days before today is treated as closed (late corrections settle). */
    static final int CLOSED_AFTER_DAYS = 7;

    @Cacheable(
            value = CacheConfig.CACHE_PARTICIPATION,
            key = "#memberUuid + ':' + #from + ':' + #to",
            unless = "#result.participationRate == null")
    public ParticipationStats participation(String memberUuid, LocalDate from, LocalDate to) {
        String url = "https://api.riigikogu.ee/api/statistics/participations/member/"
                + memberUuid + "?startDate=" + from + "&endDate=" + to;
        ParticipationStats fresh = null;
        try {
            Map<String, Integer> sum = sumOverWindows("participation", memberUuid, from, to,
                    (f, t) -> client.fetchParticipationStats(memberUuid, f, t),
                    "sittings", "participated");
            int total = sum.get("sittings");
            int attended = sum.get("participated");
            Double rate = ratio(attended, total);
            fresh = new ParticipationStats(
                    total, attended, rate,
                    "Attendance-check presence reported by Riigikogu API (" + from + " → " + to + ")",
                    url);
        } catch (Exception e) {
            log.warn("participation stats fetch failed for {} [{} -> {}]",
                    memberUuid, from, to, e);
        }
        // A good live figure is persisted as the new last-good and returned.
        if (fresh != null && fresh.participationRate() != null) {
            cacheStore.save(memberUuid, fresh.totalSittings(), fresh.attended(),
                    fresh.participationRate(), from, to);
            return fresh;
        }
        // Live fetch failed or the source returned an empty 0/0 — serve the last value we
        // persisted so an active MP never flips to "0 of 0" during a source outage. Only fall
        // through to the "unavailable" sentinel if we have never captured a good figure yet.
        return cacheStore.lastGood(memberUuid, url)
                .orElse(fresh != null ? fresh
                        : new ParticipationStats(0, 0, null,
                                "Data currently unavailable from Riigikogu API", url));
    }

    @Cacheable(
            value = CacheConfig.CACHE_VOTING,
            key = "#memberUuid + ':' + #from + ':' + #to",
            unless = "#result.participationRate == null")
    public VotingStats voting(String memberUuid, LocalDate from, LocalDate to) {
        String url = "https://api.riigikogu.ee/api/statistics/votings/member/"
                + memberUuid + "?startDate=" + from + "&endDate=" + to;
        try {
            Map<String, Integer> sum = sumOverWindows("voting", memberUuid, from, to,
                    (f, t) -> client.fetchVotingStats(memberUuid, f, t),
                    "inFavor", "against", "abstained", "neutral", "present", "absent");
            int inFavor = sum.get("inFavor");
            int against = sum.get("against");
            int abstained = sum.get("abstained");
            int neutral = sum.get("neutral");
            int present = sum.get("present");
            int absent = sum.get("absent");
            int participated = inFavor + against + abstained;
            int total = participated + neutral + present + absent;
            Double rate = ratio(participated, total);
            return new VotingStats(
                    total, participated, rate,
                    "Voting participation = (FOR + AGAINST + ABSTAINED) / eligible roll-call votes ("
                            + from + " → " + to + ")",
                    url);
        } catch (Exception e) {
            log.warn("voting stats fetch failed for {} [{} -> {}]",
                    memberUuid, from, to, e);
            return new VotingStats(0, 0, null,
                    "Data currently unavailable from Riigikogu API", url);
        }
    }

    /**
     * Fetches each year window of [from, to] and sums the given integer fields. Any failing window
     * fails the whole call, so callers fall back exactly as before instead of showing a partial sum.
     */
    Map<String, Integer> sumOverWindows(String kind, String memberUuid, LocalDate from, LocalDate to,
                                        BiFunction<LocalDate, LocalDate, JsonNode> fetch,
                                        String... fields) {
        Map<String, Integer> sum = new HashMap<>();
        for (String f : fields) sum.put(f, 0);
        LocalDate closedBefore = LocalDate.now().minusDays(CLOSED_AFTER_DAYS);
        for (YearWindows.Window w : YearWindows.of(from, to)) {
            JsonNode json;
            if (w.to().isBefore(closedBefore)) {
                String key = kind + "|" + memberUuid + "|" + w.from() + "|" + w.to();
                json = closedWindows.get(key);
                if (json == null) {
                    json = fetch.apply(w.from(), w.to());
                    if (json != null) closedWindows.put(key, json);
                }
            } else {
                json = fetch.apply(w.from(), w.to());
            }
            for (String f : fields) sum.merge(f, asInt(json, f), Integer::sum);
        }
        return sum;
    }

    private static int asInt(JsonNode json, String key) {
        if (json == null || !json.hasNonNull(key) || !json.get(key).canConvertToInt()) return 0;
        return json.get(key).asInt();
    }

    private static Double ratio(int num, int den) {
        return den == 0 ? null : (double) num / (double) den;
    }
}
