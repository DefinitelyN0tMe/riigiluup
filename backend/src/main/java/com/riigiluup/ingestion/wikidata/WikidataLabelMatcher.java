package com.riigiluup.ingestion.wikidata;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Fallback matcher for MPs the main cross-reference missed because their Wikidata item has no
 * "member of the Riigikogu" (P39 Q21100241) statement yet. Candidates are humans whose exact
 * Estonian label equals the MP's name. Deliberately conservative: a wrong identity is worse than
 * a missing link.
 *
 * <ul>
 *   <li>MP has a date of birth: exactly one candidate must share it (day precision), or share the
 *       year when Wikidata only records the year.</li>
 *   <li>MP has no date of birth: the name must resolve to exactly one candidate, who must be an
 *       Estonian citizen (P27 Q191) born in {@value #MIN_BIRTH_YEAR_NAME_ONLY} or later, so a
 *       historical namesake is never picked.</li>
 * </ul>
 */
final class WikidataLabelMatcher {

    static final int MIN_BIRTH_YEAR_NAME_ONLY = 1940;

    /** Wikidata time precision codes: 11 = day, 9 = year. */
    static final int PRECISION_DAY = 11;
    static final int PRECISION_YEAR = 9;

    record Mp(UUID id, String fullName, LocalDate dateOfBirth) {
    }

    record Dob(LocalDate date, int precision) {
    }

    record Candidate(String qid, String label, List<Dob> dobs, boolean estonianCitizen) {
    }

    private WikidataLabelMatcher() {
    }

    /**
     * @param taken QIDs already linked to some member; never assigned twice
     * @return member id → QID for the confident matches only
     */
    static Map<UUID, String> match(List<Mp> mps, List<Candidate> candidates, Set<String> taken) {
        Map<String, List<Candidate>> byLabel = new HashMap<>();
        for (Candidate c : candidates) {
            byLabel.computeIfAbsent(key(c.label()), k -> new ArrayList<>()).add(c);
        }
        Map<String, Integer> ourNameFreq = new HashMap<>();
        for (Mp m : mps) ourNameFreq.merge(key(m.fullName()), 1, Integer::sum);

        Map<UUID, String> out = new LinkedHashMap<>();
        Set<String> used = new HashSet<>(taken);
        for (Mp m : mps) {
            String k = key(m.fullName());
            if (ourNameFreq.get(k) != 1) continue; // two of ours share the name: can't tell apart
            List<Candidate> cands = byLabel.getOrDefault(k, List.of());
            Candidate pick = m.dateOfBirth() != null
                    ? single(cands.stream().filter(c -> dobMatches(c, m.dateOfBirth())).toList())
                    : nameOnly(cands);
            if (pick == null || used.contains(pick.qid())) continue;
            used.add(pick.qid());
            out.put(m.id(), pick.qid());
        }
        return out;
    }

    private static Candidate nameOnly(List<Candidate> cands) {
        Candidate c = single(cands);
        if (c == null || !c.estonianCitizen()) return null;
        boolean modern = !c.dobs().isEmpty()
                && c.dobs().stream().allMatch(d -> d.date().getYear() >= MIN_BIRTH_YEAR_NAME_ONLY);
        return modern ? c : null;
    }

    static boolean dobMatches(Candidate c, LocalDate ours) {
        for (Dob d : c.dobs()) {
            if (d.precision() >= PRECISION_DAY && d.date().equals(ours)) return true;
            if (d.precision() == PRECISION_YEAR && d.date().getYear() == ours.getYear()) return true;
        }
        return false;
    }

    private static Candidate single(List<Candidate> list) {
        return list.size() == 1 ? list.get(0) : null;
    }

    private static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
