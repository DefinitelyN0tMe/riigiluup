package com.riigiluup.ingestion.wikidata;

import com.riigiluup.ingestion.wikidata.WikidataLabelMatcher.Candidate;
import com.riigiluup.ingestion.wikidata.WikidataLabelMatcher.Dob;
import com.riigiluup.ingestion.wikidata.WikidataLabelMatcher.Mp;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.riigiluup.ingestion.wikidata.WikidataLabelMatcher.PRECISION_DAY;
import static com.riigiluup.ingestion.wikidata.WikidataLabelMatcher.PRECISION_YEAR;
import static org.assertj.core.api.Assertions.assertThat;

class WikidataLabelMatcherTest {

    private static Mp mp(String name, String dob) {
        return new Mp(UUID.nameUUIDFromBytes(name.getBytes()), name, dob == null ? null : LocalDate.parse(dob));
    }

    private static Candidate cand(String qid, String label, String dob, int prec, boolean ee) {
        List<Dob> dobs = dob == null ? List.of() : List.of(new Dob(LocalDate.parse(dob), prec));
        return new Candidate(qid, label, dobs, ee);
    }

    @Test
    void exactNameAndBirthDateLinksAnMpWithoutTheRiigikoguStatement() {
        Mp kadastik = mp("Mario Kadastik", "1981-11-05");
        Map<UUID, String> r = WikidataLabelMatcher.match(List.of(kadastik),
                List.of(cand("Q60649257", "Mario Kadastik", "1981-11-05", PRECISION_DAY, true)), Set.of());
        assertThat(r).containsEntry(kadastik.id(), "Q60649257");
    }

    @Test
    void birthDatePicksTheRightOneOfTwoNamesakes() {
        Mp kallas = mp("Madis Kallas", "1981-04-22");
        Map<UUID, String> r = WikidataLabelMatcher.match(List.of(kallas), List.of(
                cand("Q12369450", "Madis Kallas", "1981-04-22", PRECISION_DAY, true),
                cand("Q12369451", "Madis Kallas", "1986-01-01", PRECISION_YEAR, true)), Set.of());
        assertThat(r).containsEntry(kallas.id(), "Q12369450");
    }

    @Test
    void yearOnlyDateInWikidataMatchesOnTheYear() {
        Mp uibo = mp("Toomas Uibo", "1971-08-29");
        Map<UUID, String> r = WikidataLabelMatcher.match(List.of(uibo),
                List.of(cand("Q117404873", "Toomas Uibo", "1971-01-01", PRECISION_YEAR, true)), Set.of());
        assertThat(r).containsEntry(uibo.id(), "Q117404873");
    }

    @Test
    void differingBirthDateIsNotLinked() {
        Mp m = mp("Züleyxa Izmailova", "1985-06-13");
        Map<UUID, String> r = WikidataLabelMatcher.match(List.of(m),
                List.of(cand("Q29420289", "Züleyxa Izmailova", "1985-06-15", PRECISION_DAY, true)), Set.of());
        assertThat(r).isEmpty();
    }

    @Test
    void withoutOurBirthDateOnlyASingleModernEstonianIsAccepted() {
        Mp tsahkna = mp("Margus Tsahkna", null);
        Mp leppik = mp("Jaan Leppik", null);
        Mp foreign = mp("Some Name", null);
        Map<UUID, String> r = WikidataLabelMatcher.match(List.of(tsahkna, leppik, foreign), List.of(
                cand("Q11716283", "Margus Tsahkna", "1977-04-13", PRECISION_DAY, true),
                cand("Q16406260", "Jaan Leppik", "1861-03-21", PRECISION_DAY, true),
                cand("Q1", "Some Name", "1970-01-01", PRECISION_DAY, false)), Set.of());
        assertThat(r).containsOnlyKeys(tsahkna.id());
    }

    @Test
    void ambiguousNameWithoutBirthDateAndAlreadyUsedQidsAreSkipped() {
        Mp a = mp("Ann Saar", null);
        Mp b = mp("Mari Mets", "1980-01-02");
        Map<UUID, String> r = WikidataLabelMatcher.match(List.of(a, b), List.of(
                cand("Q10", "Ann Saar", "1970-01-01", PRECISION_DAY, true),
                cand("Q11", "Ann Saar", "1975-01-01", PRECISION_DAY, true),
                cand("Q12", "Mari Mets", "1980-01-02", PRECISION_DAY, true)), Set.of("Q12"));
        assertThat(r).isEmpty();
    }

    @Test
    void labelsAreEscapedForTheSparqlLiteral() {
        assertThat(WikidataImporter.sparqlEscape("a\"b\\c")).isEqualTo("a\\\"b\\\\c");
    }
}
