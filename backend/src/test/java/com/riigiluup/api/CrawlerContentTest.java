package com.riigiluup.api;

import com.riigiluup.initiative.Initiative;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class CrawlerContentTest {

    @Test
    void escapesHtmlSoSourceTextCanNeverInjectMarkup() {
        Initiative i = Initiative.builder()
                .title("Pealkiri <script>alert(1)</script> & \"jutumärgid\"")
                .authors("A <b>B</b>")
                .signatureCount(1234)
                .publishedAt(Instant.parse("2026-03-01T10:00:00Z"))
                .build();

        CrawlerContent.Page p = CrawlerContent.initiative(i);

        assertThat(p.bodyHtml()).doesNotContain("<script>").doesNotContain("<b>B</b>")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp; &quot;jutumärgid&quot;")
                .contains("Allkirju: 1234")
                .contains("avaldatud 01.03.2026");
    }

    @Test
    void jsonStringsCannotCloseTheScriptElement() {
        String js = CrawlerContent.js("x</script><script>alert(1)</script>\"\\");
        assertThat(js).doesNotContain("</script>").doesNotContain("<").doesNotContain(">")
                .startsWith("\"").endsWith("\"")
                .contains("\\u003c/script\\u003e").contains("\\\"").contains("\\\\");
    }

    @Test
    void percentUsesTheReadersDecimalSeparator() {
        assertThat(CrawlerContent.pct(0.603358, Locale.forLanguageTag("et"))).isEqualTo("60,3%");
        assertThat(CrawlerContent.pct(0.603358, Locale.forLanguageTag("ru"))).isEqualTo("60,3%");
        assertThat(CrawlerContent.pct(0.603358, Locale.ENGLISH)).isEqualTo("60.3%");
    }

    @Test
    void initiativeWithoutOptionalFieldsStillRenders() {
        CrawlerContent.Page p = CrawlerContent.initiative(Initiative.builder().build());
        assertThat(p.title()).isEqualTo("Kollektiivne pöördumine — Riigiluup");
        assertThat(p.bodyHtml()).contains("<h1>Kollektiivne pöördumine</h1>").doesNotContain("null");
    }

    @Test
    void hubPagesLinkEveryEntityAndEscapeNames() {
        var mps = java.util.List.of(
                new CrawlerContent.MpLink("jaak-aab", "Jaak Aab", "Fraktsioon <x>"),
                new CrawlerContent.MpLink("a-b", "A \"B\" & C", null));
        CrawlerContent.Page p = CrawlerContent.politiciansList(mps);
        assertThat(p.bodyHtml())
                .contains("href=\"https://riigiluup.ee/politicians/jaak-aab\"")
                .contains("href=\"https://riigiluup.ee/politicians/a-b\"")
                .contains("(Fraktsioon &lt;x&gt;)")
                .contains("A &quot;B&quot; &amp; C")
                .contains("2 saadikut");

        var bill = new CrawlerContent.BillLink(java.util.UUID.fromString("00000000-0000-0000-0000-000000000001"),
                903, "SE", "Ravimiseaduse <muutmise> eelnõu", java.time.LocalDate.of(2026, 9, 15));
        CrawlerContent.Page home = CrawlerContent.home(
                java.util.List.of(new CrawlerContent.NamedCount("Eesti Reformierakonna fraktsioon", 35)),
                101, java.util.List.of(bill), java.util.List.of());
        assertThat(home.bodyHtml())
                .contains("Praeguses koosseisus on 101 saadikut")
                .contains("903 SE: Ravimiseaduse &lt;muutmise&gt; eelnõu")
                .contains("/legislation/00000000-0000-0000-0000-000000000001")
                .contains("(15.09.2026)")
                .doesNotContain("<muutmise>");
    }

    @Test
    void analyticsMirrorsPageRoundingAndSurvivesMissingSections() {
        var latency = new com.riigiluup.analytics.AnalyticsDto.ResponseLatencyBoard(java.util.List.of(
                new com.riigiluup.analytics.AnalyticsDto.ResponseLatencyItem("Kristen Michal", "peaminister Kristen Michal",
                        153, 128, 44, 47.0, 8),
                new com.riigiluup.analytics.AnalyticsDto.ResponseLatencyItem("A <b>", null, 10, 0, 0, null, 0)),
                java.time.LocalDate.of(2023, 4, 10), Instant.now());
        var agreement = new com.riigiluup.analytics.AnalyticsDto.FactionAgreementMatrix(
                java.util.List.of(
                        new com.riigiluup.analytics.AnalyticsDto.FactionCell("1", "F1", "Reform", "x", 36),
                        new com.riigiluup.analytics.AnalyticsDto.FactionCell("2", "F2", "EKRE", "x", 9),
                        new com.riigiluup.analytics.AnalyticsDto.FactionCell("3", "F3", "Uus", "x", 1)),
                java.util.List.of(java.util.List.of(1.0, 0.1994, 0.5), java.util.Arrays.asList(0.1994, 1.0, null),
                        java.util.Arrays.asList(0.5, null, 1.0)),
                java.util.List.of(java.util.List.of(10, 1389, 5), java.util.List.of(1389, 10, 5), java.util.List.of(5, 0, 5)),
                1638, Instant.now());

        CrawlerContent.Page p = CrawlerContent.analytics(new CrawlerContent.AnalyticsData(
                latency, agreement, null, null, null, null, null, null, null, null));

        assertThat(p.title()).isEqualTo("Analüütika — Riigiluup");
        assertThat(p.bodyHtml())
                .contains("Kristen Michal (peaminister): 153 küsimust, 34% tähtaegselt, vastuse mediaan 47 päeva, üle tähtaja praegu: 8")
                .contains("kokku 163 küsimust ja arupärimist, neist 128 on vastatud, 44 tähtaegselt (34% vastatutest)")
                .contains("alates 10.04.2023")
                .contains("A &lt;b&gt;: 10 küsimust</li>")
                .contains("Reform ja EKRE: 20% (1389 hääletust)")
                .doesNotContain("EKRE ja Uus")
                .doesNotContain("<b>")
                .doesNotContain("null")
                .doesNotContain("XI. Kõige aktiivsemad");
    }

    private static LegislationDetailDto bill(String phase, String stage, java.time.LocalDate accepted) {
        return new LegislationDetailDto(java.util.UUID.fromString("00000000-0000-0000-0000-000000000127"), "x",
                127, 15, "SE", "Ravimiseaduse muutmise seaduse eelnõu", null, phase, stage, null, null,
                java.time.LocalDate.of(2023, 10, 25), java.time.LocalDate.of(2023, 6, 1), accepted, null, null, null,
                java.util.List.of(new LegislationDetailDto.StageDto("EFFECTUATION", null, null, 1)),
                java.util.List.of(), java.util.List.of(), null, "https://www.riigikogu.ee/tegevus/eelnoud/eelnou/x",
                null, null, java.util.List.of(), java.util.List.of());
    }

    @Test
    void billStatusReflectsTheRealOutcomeNotAlwaysInProceedings() {
        CrawlerContent.Page rejected = CrawlerContent.legislation(bill("REJECTED", "TAGASI_LYKATUD", null));
        assertThat(rejected.bodyHtml())
                .contains("Seaduse eelnõu 127 SE (XV Riigikogu), algatatud 01.06.2023. Tagasi lükatud.")
                .contains("Status: rejected").contains("Статус: отклонён")
                .doesNotContain("menetluses").doesNotContain("EFFECTUATION").contains("Jõustumine");
        assertThat(rejected.jsonLd()).doesNotContain("legislationPassedBy");

        CrawlerContent.Page adopted = CrawlerContent.legislation(
                bill("ADOPTED", "VASTU_VOETUD", java.time.LocalDate.of(2024, 2, 14)));
        assertThat(adopted.bodyHtml()).contains("Vastu võetud 14.02.2024.");
        assertThat(adopted.jsonLd()).contains("legislationPassedBy");

        assertThat(CrawlerContent.legislation(bill("IN_READINGS", "TEINE_LUGEMINE", null)).bodyHtml())
                .contains("Riigikogu menetluses (teine lugemine).");
        assertThat(CrawlerContent.legislation(bill("OTHER", "VALJA_LANGENUD_KOOSEISU_LOPPEMISEGA", null)).bodyHtml())
                .contains("Menetlusest välja langenud Riigikogu koosseisu volituste lõppemisega.");
    }

    @Test
    void attendanceCheckIsNotRenderedAsAVote() {
        var v = new VoteDetailDto(java.util.UUID.randomUUID(), "x", 104293, "ATTENDANCE_CHECK", null,
                "Kohaloleku kontroll", null, "Täiskogu istung", Instant.parse("2026-09-28T12:00:00Z"), null,
                0, 0, 101, 0, 91, 10, null, java.util.List.of(), java.util.List.of(),
                "https://api.riigikogu.ee/api/votings/x", "https://www.riigikogu.ee/x");
        CrawlerContent.Page p = CrawlerContent.vote(v);
        assertThat(p.bodyHtml())
                .contains("Kohaloleku kontroll Riigikogu täiskogus, 28.09.2026 15:00")
                .contains("Kohal: 91; puudus: 10")
                .contains("91 present, 10 absent")
                .contains("href=\"https://www.riigikogu.ee/x\"")
                .doesNotContain("ei hääletanud").doesNotContain("Nimeline hääletus");
        assertThat(p.title()).isEqualTo("Kohaloleku kontroll 28.09.2026 — Riigiluup");
    }

    @Test
    void textPageRendersDictionaryInOrderAndSkipsPlaceholders() throws Exception {
        var node = new com.fasterxml.jackson.databind.ObjectMapper().readTree("""
                {"title":"Riigiluubist","intro":"Riigiluup on <avalik> tööriist.","editorial":"Toimetuse hoiak",
                 "list":{"members":"Saadikute profiilid.","count":"{{count}} saadikut"},
                 "wikidata":{"title":"Wikidata","what":"Erakondlik kuuluvus."}}
                """);
        CrawlerContent.Page p = CrawlerContent.textPage("Riigiluubist", "Kirjeldus", node);
        assertThat(p.title()).isEqualTo("Riigiluubist — Riigiluup");
        assertThat(p.bodyHtml())
                .contains("<h1>Riigiluubist</h1><p>Riigiluup on &lt;avalik&gt; tööriist.</p><p>Toimetuse hoiak</p>")
                .contains("<p>Saadikute profiilid.</p>")
                .contains("<h2>Wikidata</h2><p>Erakondlik kuuluvus.</p>")
                .doesNotContain("{{count}}")
                .doesNotContain("<avalik>");
    }

    @Test
    void languageFromQueryParameterDefaultsToEstonian() {
        assertThat(CrawlerLang.of(null)).isEqualTo(CrawlerLang.ET);
        assertThat(CrawlerLang.of("RU")).isEqualTo(CrawlerLang.RU);
        assertThat(CrawlerLang.of("en")).isEqualTo(CrawlerLang.EN);
        assertThat(CrawlerLang.of("de")).isEqualTo(CrawlerLang.ET);
        assertThat(CrawlerLang.ET.url("/analytics")).isEqualTo("https://riigiluup.ee/analytics");
        assertThat(CrawlerLang.RU.url("/")).isEqualTo("https://riigiluup.ee/?lng=ru");
    }

    @Test
    void translatedHubPagesKeepFiguresLinkInTheirLanguageAndEscape() {
        var mps = java.util.List.of(
                new CrawlerContent.MpLink("jaak-aab", "Jaak Aab", "Eesti Keskerakonna fraktsioon"),
                new CrawlerContent.MpLink("a-b", "A <b>", "Fraktsiooni mittekuuluvad Riigikogu liikmed"));
        CrawlerContent.Page ru = CrawlerContentTranslated.politiciansList(mps, CrawlerLang.RU);
        assertThat(ru.bodyHtml())
                .contains("<article lang=\"ru\"><h1>Депутаты Рийгикогу</h1>")
                .contains("Депутатов в нынешнем составе Рийгикогу: 2.")
                .contains("href=\"https://riigiluup.ee/politicians/jaak-aab?lng=ru\"")
                .contains("(Eesti Keskerakonna fraktsioon)")
                .contains("(Депутаты вне фракций)")
                .contains("A &lt;b&gt;")
                .contains("приводятся на эстонском языке")
                .doesNotContain("<b>").doesNotContain("saadikut");
        CrawlerContent.Page en = CrawlerContentTranslated.politiciansList(mps, CrawlerLang.EN);
        assertThat(en.bodyHtml()).contains("Members of the current Riigikogu: 2.")
                .contains("/politicians/a-b?lng=en").contains("(MPs not in any parliamentary group)");
        assertThat(en.title()).isEqualTo("MPs — Riigiluup");

        CrawlerContent.Page home = CrawlerContentTranslated.home(
                java.util.List.of(new CrawlerContent.NamedCount("Eesti Reformierakonna fraktsioon", 36)), 101,
                java.util.List.of(), java.util.List.of(), CrawlerLang.RU);
        assertThat(home.bodyHtml()).contains("Депутатов в нынешнем составе: 101.")
                .contains("Eesti Reformierakonna fraktsioon: 36")
                .contains("href=\"https://riigiluup.ee/analytics?lng=ru\"")
                .contains("href=\"https://riigiluup.ee/legislation?lng=ru\"");
        assertThat(home.title()).isEqualTo("Прозрачность Рийгикогу — Riigiluup");
    }

    @Test
    void translatedAnalyticsUsesSameNumbersAndLocalSeparators() {
        var latency = new com.riigiluup.analytics.AnalyticsDto.ResponseLatencyBoard(java.util.List.of(
                new com.riigiluup.analytics.AnalyticsDto.ResponseLatencyItem("Kristen Michal", "peaminister Kristen Michal",
                        153, 128, 44, 47.0, 8)),
                java.time.LocalDate.of(2023, 4, 10), Instant.now());
        var agreement = new com.riigiluup.analytics.AnalyticsDto.FactionAgreementMatrix(
                java.util.List.of(
                        new com.riigiluup.analytics.AnalyticsDto.FactionCell("1", "F1", "Reform", "x", 36),
                        new com.riigiluup.analytics.AnalyticsDto.FactionCell("2", "F2", "Sõltumatud", "x", 20)),
                java.util.List.of(java.util.List.of(1.0, 0.1994), java.util.List.of(0.1994, 1.0)),
                java.util.List.of(java.util.List.of(10, 1389), java.util.List.of(1389, 10)),
                1638, Instant.now());
        var data = new CrawlerContent.AnalyticsData(latency, agreement, null, null, null, null, null, null, null, null);

        CrawlerContent.Page ru = CrawlerContentTranslated.analytics(data, CrawlerLang.RU);
        assertThat(ru.bodyHtml())
                .contains("XIV. Кто отвечает в срок")
                .contains("Kristen Michal (peaminister): вопросов 153, в срок 34%, медиана ответа 47 дн., просрочено сейчас: 8")
                .contains("(с 10.04.2023)")
                .contains("Reform и Вне фракции: 20% (голосований: 1389)")
                .doesNotContain("null").doesNotContain("XI. ");
        CrawlerContent.Page en = CrawlerContentTranslated.analytics(data, CrawlerLang.EN);
        assertThat(en.bodyHtml())
                .contains("Kristen Michal (peaminister): questions 153, on time 34%, median answer time 47 days, overdue now: 8")
                .contains("Reform and Unaffiliated: 20% (votes: 1389)");
    }

    @Test
    void languageLinksPointToTheOtherTwoVersions() {
        String body = OgShellController.withLanguageLinks("<main><p>x</p></main>", "/analytics", CrawlerLang.RU);
        assertThat(body)
                .contains("<a href=\"https://riigiluup.ee/analytics\" hreflang=\"et\">Eesti keeles</a>")
                .contains("<a href=\"https://riigiluup.ee/analytics?lng=en\" hreflang=\"en\">In English</a>")
                .doesNotContain("lng=ru")
                .endsWith("</p></main>");
    }

    @Test
    void translatedVoteAndBillPagesKeepTheSameTallyAndOutcome() {
        var v = new VoteDetailDto(java.util.UUID.randomUUID(), "x", 104293, "ATTENDANCE_CHECK", null,
                "Kohaloleku kontroll", null, "Täiskogu istung", Instant.parse("2026-09-28T12:00:00Z"), null,
                0, 0, 101, 0, 91, 10, null, java.util.List.of(), java.util.List.of(),
                "https://api.riigikogu.ee/api/votings/x", "https://www.riigikogu.ee/x");
        CrawlerContent.Page ru = CrawlerContentTranslated.vote(v, CrawlerLang.RU);
        assertThat(ru.bodyHtml())
                .contains("Проверка присутствия на пленарном заседании Рийгикогу, 28.09.2026 15:00")
                .contains("Присутствовали: 91; отсутствовали: 10")
                .doesNotContain("не голосовали");
        assertThat(ru.title()).isEqualTo("Kohaloleku kontroll 28.09.2026 — Riigiluup");

        CrawlerContent.Page rejected = CrawlerContentTranslated.legislation(bill("REJECTED", "TAGASI_LYKATUD", null), CrawlerLang.RU);
        assertThat(rejected.bodyHtml())
                .contains("Законопроект 127 SE (XV созыв Рийгикогу), внесён 01.06.2023. Статус: отклонён.")
                .contains("Вступление в силу")
                .doesNotContain("EFFECTUATION");
        CrawlerContent.Page adopted = CrawlerContentTranslated.legislation(
                bill("ADOPTED", "VASTU_VOETUD", java.time.LocalDate.of(2024, 2, 14)), CrawlerLang.EN);
        assertThat(adopted.bodyHtml()).contains("Bill 127 SE (XV Riigikogu), initiated 01.06.2023. Status: adopted 14.02.2024.");
        assertThat(adopted.jsonLd()).contains("legislationPassedBy").contains("?lng=en");
    }
}
