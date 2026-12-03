package com.riigiluup.api;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.riigiluup.api.CrawlerContent.capitalize;
import static com.riigiluup.api.CrawlerContent.cell;
import static com.riigiluup.api.CrawlerContent.esc;
import static com.riigiluup.api.CrawlerContent.intCell;
import static com.riigiluup.api.CrawlerContent.js;
import static com.riigiluup.api.CrawlerContent.li;
import static com.riigiluup.api.CrawlerContent.localStamp;
import static com.riigiluup.api.CrawlerContent.pct;

/**
 * Russian and English versions of the crawler pages (served at {@code ?lng=ru} / {@code ?lng=en}).
 * Same DTOs, same figures, same section numbers and the same neutral wording as the Estonian pages in
 * {@link CrawlerContent}, which stay the reference and are left untouched. Proper names from the source
 * (factions, committees, offices, bill and vote titles, districts) stay in Estonian, as on the site;
 * every page says so. Counts are written as "label: N" so no Russian plural form can come out wrong.
 */
final class CrawlerContentTranslated {

    private CrawlerContentTranslated() {}

    private static final ZoneId TALLINN = ZoneId.of("Europe/Tallinn");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    // ---------------------------------------------------------------- shared bits

    /** Footer: brand line, the note on Estonian proper names, methodology link. */
    static String wrap(StringBuilder body, CrawlerLang l) {
        return "<main data-crawler-summary=\"riigiluup\" lang=\"" + l.code + "\">" + body
                + "<p>" + l.t("", "Названия фракций, комиссий, должностей, законопроектов и голосований приводятся "
                        + "на эстонском языке, как в официальном источнике.",
                        "Names of parliamentary groups, committees, offices, bills and votes are given in Estonian, "
                        + "as in the official source.") + "</p>"
                + "<p><a href=\"" + l.url("/") + "\">Riigiluup</a>: "
                + l.t("", "открытые данные Рийгикогу в понятном виде. Факты, а не оценки.",
                        "the Riigikogu's open data, made readable. Facts, not judgements.")
                + " <a href=\"" + l.url("/methodology") + "\">" + l.t("", "Методология", "Methodology") + "</a></p></main>";
    }

    /** The non-attached MPs' faction (and the api's short label "Sõltumatud") in the reader's language. */
    static String faction(String name, CrawlerLang l) {
        if (name == null) return null;
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.contains("mittekuuluv")) {
            return l.t(name, "Депутаты вне фракций", "MPs not in any parliamentary group");
        }
        if (name.equals("Sõltumatud")) return l.t(name, "Вне фракции", "Unaffiliated");
        return name;
    }

    private static boolean nonAttached(String faction) {
        return faction != null && faction.toLowerCase(Locale.ROOT).contains("mittekuuluv");
    }

    private static String source(String url, String label) {
        if (url == null || url.isBlank()) return "";
        return "<p>" + label + "<a href=\"" + esc(url) + "\">" + esc(url) + "</a></p>";
    }

    // ---------------------------------------------------------------- MP

    static CrawlerContent.Page politician(PoliticianProfileDto p, CrawlerLang l) {
        String name = p.fullName();
        String faction = p.faction() != null ? p.faction().name() : null;
        boolean nonAttached = nonAttached(faction);
        String role = p.active()
                ? l.t("Riigikogu liige", "Депутат Рийгикогу", "Member of the Riigikogu")
                : l.t("Endine Riigikogu liige", "Бывший депутат Рийгикогу", "Former member of the Riigikogu");
        String of = l.t("/", "из", "of");
        Locale loc = l.locale();

        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>").append(esc(name)).append("</h1>");
        b.append("<p>").append(role).append(l.t("", ", парламента Эстонии", ", the parliament of Estonia"));
        if (nonAttached) b.append(". ").append(l.t("", "Не входит ни в одну фракцию", "Not a member of any parliamentary group"));
        else if (faction != null) b.append(". ").append(l.t("", "Фракция: ", "Parliamentary group: ")).append(esc(faction));
        if (p.electoralDistrict() != null) {
            b.append(". ").append(l.t("", "Избирательный округ: ", "Electoral district: ")).append(esc(p.electoralDistrict()));
        }
        b.append(".</p><ul>");
        List<String> descBits = new ArrayList<>();
        if (p.voting() != null && p.voting().totalVotings() > 0) {
            String pct = pct(p.voting().participationRate(), loc);
            // "из N" with a number ending in 1 needs the singular in Russian, so the noun stays out of it.
            b.append(li(l.t("", "Участие в зарегистрированных голосованиях: ", "Voting participation: ") + pct + " ("
                    + p.voting().participated() + " " + of + " " + p.voting().totalVotings()
                    + l.t("", "", " recorded votes") + ")"));
            descBits.add(l.t("", "участие в голосованиях ", "voting participation ") + pct);
        }
        if (p.participation() != null && p.participation().totalSittings() > 0) {
            b.append(li(l.t("", "Присутствие на заседаниях: ", "Sitting attendance: ")
                    + pct(p.participation().participationRate(), loc) + " (" + p.participation().attended() + " " + of + " "
                    + p.participation().totalSittings() + ")"));
        }
        if (p.attendanceChecks() != null && p.attendanceChecks().totalSittings() > 0) {
            b.append(li(l.t("", "Присутствие на проверках: ", "Present at attendance checks: ")
                    + pct(p.attendanceChecks().participationRate(), loc) + " (" + p.attendanceChecks().attended() + " " + of + " "
                    + p.attendanceChecks().totalSittings() + ")"));
        }
        if (p.activity() != null) {
            var a = p.activity();
            b.append(li(l.t("", "Выступления по стенограмме пленарных заседаний: ", "Speeches in the plenary stenogram: ")
                    + a.speeches() + l.t("", "; вопросы: ", "; questions: ") + a.questions()
                    + l.t("", "; интерпелляции: ", "; interpellations: ") + a.interpellations()
                    + l.t("", "; письменные вопросы: ", "; written questions: ") + a.writtenQuestions()));
            descBits.add(l.t("", "выступлений по стенограмме: ", "speeches in the stenogram: ") + a.speeches());
        }
        if (p.election() != null && p.election().personalVotes() > 0) {
            b.append(li(l.t("", "Личных голосов на выборах в Рийгикогу 2023 года: ", "Personal votes in the 2023 Riigikogu election: ")
                    + p.election().personalVotes()
                    + (p.election().partyName() != null
                            ? " (" + l.t("", "список: ", "list: ") + esc(p.election().partyName()) + ")" : "")));
        }
        if (p.committees() != null && !p.committees().isEmpty()) {
            List<String> names = p.committees().stream().map(PoliticianProfileDto.GroupMembershipDto::name)
                    .filter(n -> n != null && !n.isBlank()).toList();
            if (!names.isEmpty()) b.append(li(l.t("", "Комиссии: ", "Committees: ") + esc(String.join(", ", names))));
        }
        b.append("</ul>");
        b.append(source(p.officialProfileUrl(), l.t("", "Источник: официальный профиль на сайте Рийгикогу, ",
                "Source: official profile on the Riigikogu website, ")));
        b.append("</article>");

        String desc = name + ": " + role.toLowerCase(Locale.ROOT).replace("рийгикогу", "Рийгикогу").replace("riigikogu", "Riigikogu")
                + (nonAttached ? l.t("", ", вне фракций", ", not in any parliamentary group") : faction != null ? ", " + faction : "")
                + (descBits.isEmpty() ? "" : ". " + capitalize(String.join(", ", descBits)))
                + l.t("", ". По открытым данным Рийгикогу.", ". From the Riigikogu's open data.");

        List<String> sameAs = new ArrayList<>();
        CrawlerContent.addIf(sameAs, p.officialProfileUrl());
        CrawlerContent.addIf(sameAs, p.wikipediaUrlEt());
        CrawlerContent.addIf(sameAs, p.wikipediaUrlEn());
        if (p.wikidataQid() != null && !p.wikidataQid().isBlank()) sameAs.add("https://www.wikidata.org/wiki/" + p.wikidataQid());
        StringBuilder ld = new StringBuilder("{\"@context\":\"https://schema.org\",\"@type\":\"Person\"");
        ld.append(",\"name\":").append(js(name)).append(",\"url\":").append(js(l.url("/politicians/" + p.slug())));
        ld.append(",\"jobTitle\":").append(js(role));
        if (faction != null && !nonAttached) ld.append(",\"memberOf\":{\"@type\":\"Organization\",\"name\":").append(js(faction)).append('}');
        if (!sameAs.isEmpty()) ld.append(",\"sameAs\":").append(CrawlerContent.jsArr(sameAs));
        ld.append('}');
        return new CrawlerContent.Page(name + " — Riigiluup", desc, wrap(b, l), ld.toString());
    }

    // ---------------------------------------------------------------- home and MP list

    static CrawlerContent.Page home(List<CrawlerContent.NamedCount> factions, long activeMps,
                                    List<CrawlerContent.BillLink> bills, List<CrawlerContent.VoteLink> votes, CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Riigiluup: открытые данные Рийгикогу в понятном виде",
                        "Riigiluup: the Riigikogu's open data, made readable")).append("</h1><p>")
                .append(l.t("",
                        "Бесплатный и независимый гражданский сайт Riigiluup собирает в одном месте открытые данные "
                        + "парламента Эстонии, Рийгикогу: как голосует каждый депутат, какие законопроекты рассматриваются, "
                        + "что говорится на заседаниях и как быстро министры отвечают на вопросы депутатов. Каждая цифра "
                        + "ведёт к официальному источнику. На сайте нет оценок и рейтингов, и он не связан ни с одной партией.",
                        "Riigiluup is a free, independent citizen-built site that brings together the open data of Estonia's "
                        + "parliament, the Riigikogu: how each MP votes, which bills are in proceedings, what is said at "
                        + "sittings and how quickly ministers answer MPs' questions. Every figure links to its official "
                        + "source. The site has no ratings or rankings and is not affiliated with any party."))
                .append("</p>");
        b.append("<h2>").append(l.t("", "Состав Рийгикогу", "Composition of the Riigikogu")).append("</h2><p>")
                .append(l.t("", "Депутатов в нынешнем составе: ", "Members in the current composition: ")).append(activeMps)
                .append(".</p><ul>");
        for (var f : factions) b.append(li(esc(faction(f.name(), l)) + ": " + f.count()));
        b.append("</ul><p>")
                .append(link(l.url("/politicians"), l.t("", "Все депутаты", "All MPs"))).append(" · ")
                .append(link(l.url("/legislation"), l.t("", "Законопроекты", "Bills"))).append(" · ")
                .append(link(l.url("/votes"), l.t("", "Голосования", "Votes"))).append(" · ")
                .append(link(l.url("/analytics"), l.t("", "Аналитика", "Analytics"))).append(" · ")
                .append(link(l.url("/methodology"), l.t("", "Методология", "Methodology"))).append("</p>");
        appendBills(b, l.t("", "Последние внесённые законопроекты", "Most recently initiated bills"), bills, 10, l);
        appendVotes(b, l.t("", "Последние голосования", "Latest votes"), votes, 10, l);
        b.append("</article>");
        return new CrawlerContent.Page(
                l.t("", "Прозрачность Рийгикогу", "Riigikogu transparency") + " — Riigiluup",
                l.t("", "Открытые данные Рийгикогу в понятном виде: как голосует каждый депутат, что он вносит и где "
                                + "баллотировался. Факты, а не оценки.",
                        "The Riigikogu's open data, made readable: how each MP votes, what they initiate and where they "
                                + "have stood for election. Facts, not judgements."),
                wrap(b, l), null);
    }

    static CrawlerContent.Page politiciansList(List<CrawlerContent.MpLink> mps, CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Депутаты Рийгикогу", "Members of the Riigikogu")).append("</h1><p>")
                .append(l.t("", "Депутатов в нынешнем составе Рийгикогу: ", "Members of the current Riigikogu: "))
                .append(mps.size()).append(". ")
                .append(l.t("", "В профиле каждого депутата: голосования, присутствие, выступления, внесённые "
                                + "законопроекты, комиссии и результаты выборов со ссылками на данные Рийгикогу.",
                        "Each profile shows votes, attendance, speeches, sponsored bills, committees and election "
                                + "results, with links to the Riigikogu's data."))
                .append("</p><ul>");
        for (var m : mps) {
            b.append("<li>").append(link(l.url("/politicians/" + m.slug()), esc(m.name())))
                    .append(m.faction() != null ? " (" + esc(faction(m.faction(), l)) + ")" : "").append("</li>");
        }
        b.append("</ul></article>");
        return new CrawlerContent.Page(l.t("", "Депутаты", "MPs") + " — Riigiluup",
                l.t("", "Депутаты нынешнего состава Рийгикогу (" + mps.size() + "): голосования, присутствие, выступления, "
                                + "законопроекты и результаты выборов.",
                        "The " + mps.size() + " members of the current Riigikogu: votes, attendance, speeches, bills and "
                                + "election results."),
                wrap(b, l), null);
    }

    private static String link(String href, String alreadyEscapedText) {
        return "<a href=\"" + esc(href) + "\">" + alreadyEscapedText + "</a>";
    }

    private static void appendBills(StringBuilder b, String heading, List<CrawlerContent.BillLink> bills, int max, CrawlerLang l) {
        if (bills == null || bills.isEmpty()) return;
        b.append("<h2>").append(heading).append("</h2><ul>");
        for (var x : bills.subList(0, Math.min(max, bills.size()))) {
            b.append("<li><a href=\"").append(esc(l.url("/legislation/" + x.id()))).append("\">")
                    .append(x.mark() != null ? x.mark() + (x.typeCode() != null ? " " + esc(x.typeCode()) : "") + ": " : "")
                    .append(esc(x.title())).append("</a>")
                    .append(x.initiated() != null ? " (" + DATE.format(x.initiated()) + ")" : "").append("</li>");
        }
        b.append("</ul>");
    }

    private static void appendVotes(StringBuilder b, String heading, List<CrawlerContent.VoteLink> votes, int max, CrawlerLang l) {
        if (votes == null || votes.isEmpty()) return;
        b.append("<h2>").append(heading).append("</h2><ul>");
        for (var v : votes.subList(0, Math.min(max, votes.size()))) {
            b.append("<li><a href=\"").append(esc(l.url("/votes/" + v.id()))).append("\">")
                    .append(esc(v.description() != null ? v.description() : "Hääletus")).append("</a>")
                    .append(v.startedAt() != null ? " (" + DATE_TIME.format(v.startedAt().atZone(TALLINN)) + ")" : "").append("</li>");
        }
        b.append("</ul>");
    }

    // ---------------------------------------------------------------- analytics

    private static final Map<String, String[]> FLOW_NODE = Map.ofEntries(
            Map.entry("initiated", new String[]{"Внесены", "Initiated"}),
            Map.entry("in_committee", new String[]{"В комиссии", "In committee"}),
            Map.entry("first_reading", new String[]{"I чтение", "1st reading"}),
            Map.entry("second_reading", new String[]{"II чтение", "2nd reading"}),
            Map.entry("third_reading", new String[]{"III чтение", "3rd reading"}),
            Map.entry("in_readings", new String[]{"На чтениях", "In readings"}),
            Map.entry("submitted", new String[]{"Представлены", "Submitted"}),
            Map.entry("adopted", new String[]{"Приняты", "Adopted"}),
            Map.entry("rejected", new String[]{"Отклонены", "Rejected"}),
            Map.entry("withdrawn", new String[]{"Отозваны", "Withdrawn"}),
            Map.entry("other", new String[]{"Прочее", "Other"}));
    private static final Map<String, String[]> FINANCE = Map.of(
            "state", new String[]{"госфинансирование", "state support"},
            "donations", new String[]{"пожертвования", "donations"},
            "membership", new String[]{"членские взносы", "membership fees"},
            "loans", new String[]{"кредиты", "loans"},
            "other", new String[]{"прочее", "other"});
    private static final Map<String, String[]> FUNNEL = Map.of(
            "targeted", new String[]{"Адресованы Рийгикогу", "Aimed at the Riigikogu"},
            "signing", new String[]{"Сбор подписей", "Collecting signatures"},
            "threshold", new String[]{"Порог подписей достигнут", "Reached the signature threshold"},
            "sent", new String[]{"Отправлены в Рийгикогу", "Sent to the Riigikogu"},
            "decided", new String[]{"Решение принято", "Decided"},
            "draftAct", new String[]{"Приняты к производству как законопроект или вопрос государственной важности",
                    "Taken up as a draft act or a matter of national importance"});
    private static final Map<String, String[]> DECISION = Map.of(
            "return", new String[]{"Возвращены заявителям", "Returned to submitters"},
            "reject", new String[]{"Отклонены", "Rejected"},
            "solve-differently", new String[]{"Решены иначе", "Resolved by other means"},
            "forward", new String[]{"Переданы", "Forwarded"},
            "forward-to-government", new String[]{"Переданы правительству", "Forwarded to the government"},
            "draft-act-or-national-matter", new String[]{"Законопроект или вопрос государственной важности",
                    "Draft act or matter of national importance"});
    private static final Map<String, String[]> MANDATE = Map.of(
            "PERSONAL", new String[]{"личный мандат", "personal mandate"},
            "DISTRICT", new String[]{"окружной мандат", "district mandate"},
            "COMPENSATION", new String[]{"компенсационный мандат", "compensation mandate"},
            "SUBSTITUTE", new String[]{"замещающий член", "substitute member"});
    /** Velocity buckets arrive with Estonian labels from AnalyticsService. */
    private static final Map<String, String[]> VELOCITY = Map.of(
            "≤ 1 näd", new String[]{"≤ 1 нед.", "≤ 1 week"},
            "≤ 1 kuu", new String[]{"≤ 1 мес.", "≤ 1 month"},
            "≤ 3 kuud", new String[]{"≤ 3 мес.", "≤ 3 months"},
            "≤ 6 kuud", new String[]{"≤ 6 мес.", "≤ 6 months"},
            "≤ 1 aasta", new String[]{"≤ 1 года", "≤ 1 year"},
            "> 1 aasta", new String[]{"> 1 года", "> 1 year"});

    private static String tr(Map<String, String[]> map, String key, String fallback, CrawlerLang l) {
        String[] v = key == null ? null : map.get(key);
        if (v == null) return fallback != null ? fallback : key;
        return l == CrawlerLang.RU ? v[0] : v[1];
    }

    /** Same sections, numbers, cuts and rounding as {@link CrawlerContent#analytics}. */
    static CrawlerContent.Page analytics(CrawlerContent.AnalyticsData d, CrawlerLang l) {
        Locale loc = l.locale();
        String days = l.t("", " дн.", " days");
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Аналитика Рийгикогу", "Riigikogu analytics")).append("</h1><p>")
                .append(l.t("",
                        "Анализ только на основе открытых данных Рийгикогу. Каждое число можно проследить до официального "
                        + "источника. Без мнений и оценок: только то, что говорят сами голосования, данные о присутствии, "
                        + "законопроекты и регистр документов. Интерактивные графики: ",
                        "Analysis based only on the Riigikogu's open data. Every figure can be traced to its official "
                        + "source. No opinions or judgements: only what the votes, attendance records, bills and the "
                        + "document register themselves show. Interactive charts: "))
                .append(link(l.url("/analytics"), "riigiluup.ee/analytics")).append(". ")
                .append(l.t("", "Методика расчёта: ", "How it is calculated: "))
                .append(link(l.url("/methodology/analytics"), l.t("", "методология", "methodology"))).append(".</p>");

        var lat = d.latency();
        if (lat != null && lat.ministers() != null && !lat.ministers().isEmpty()) {
            long total = 0, answered = 0, onTime = 0, overdue = 0;
            for (var m : lat.ministers()) {
                total += m.total(); answered += m.answered(); onTime += m.answeredOnTime(); overdue += m.overdueNow();
            }
            b.append("<section id=\"vastamise-kiirus\"><h2>")
                    .append(l.t("", "XIV. Кто отвечает в срок: скорость ответов министров",
                            "XIV. Who answers on time: how quickly ministers respond")).append("</h2><p>")
                    .append(l.t("",
                            "Интерпелляции и письменные вопросы текущего созыва" + (lat.since() != null ? " (с " + DATE.format(lat.since()) + ")" : "")
                            + " в сравнении со сроком ответа, который зафиксирован в источнике: от подачи до "
                            + "зарегистрированного письменного ответа или до пленарного заседания, на котором министр ответил "
                            + "на интерпелляцию. Министры, которым задано меньше пяти вопросов, не показаны; вопросы, "
                            + "возвращённые подателям, исключены.",
                            "Interpellations and written questions of the current term" + (lat.since() != null ? " (since " + DATE.format(lat.since()) + ")" : "")
                            + ", measured against the answer deadline recorded in the source: from submission to the "
                            + "registered written reply, or to the plenary sitting where the minister answered the "
                            + "interpellation. Ministers with fewer than five questions are not shown; questions returned "
                            + "to their submitters are excluded."))
                    .append("</p><p>")
                    .append(l.t("", "Вопросов и интерпелляций перечисленным министрам: ", "Questions and interpellations to the ministers listed: "))
                    .append(total).append(l.t("", "; получили ответ: ", "; answered: ")).append(answered)
                    .append(l.t("", "; из них в срок: ", "; of these on time: ")).append(onTime)
                    .append(answered > 0 ? " (" + Math.round(onTime * 100.0 / answered) + "%)" : "")
                    .append(l.t("", ". Сейчас без ответа после истечения срока: ", ". Unanswered past the deadline right now: "))
                    .append(overdue).append(".</p><ol>");
            for (var m : lat.ministers()) {
                String office = m.addresseeRole() == null ? null : m.addresseeRole().replace(m.addresseeName(), "").trim();
                b.append("<li>").append(esc(m.addresseeName()))
                        .append(office != null && !office.isEmpty() ? " (" + esc(office) + ")" : "")
                        .append(": ").append(l.t("", "вопросов ", "questions ")).append(m.total());
                if (m.answered() > 0) {
                    b.append(", ").append(l.t("", "в срок ", "on time ")).append(Math.round(m.answeredOnTime() * 100.0 / m.answered())).append('%');
                }
                if (m.medianDaysToAnswer() != null) {
                    b.append(", ").append(l.t("", "медиана ответа ", "median answer time ")).append(Math.round(m.medianDaysToAnswer())).append(days);
                }
                if (m.overdueNow() > 0) b.append(", ").append(l.t("", "просрочено сейчас: ", "overdue now: ")).append(m.overdueNow());
                b.append("</li>");
            }
            b.append("</ol></section>");
        }

        var ag = d.agreement();
        if (ag != null && ag.factions() != null && ag.matrix() != null) {
            b.append("<section><h2>").append(l.t("", "I. Кто с кем голосует: совпадение позиций фракций",
                            "I. Who votes with whom: agreement between parliamentary groups")).append("</h2><p>")
                    .append(l.t("", "Как часто большинство двух фракций голосовало одинаково. Учитываются только поимённые "
                                    + "голосования, в которых у обеих фракций было явное большинство (всего голосований: ",
                            "How often the majorities of two groups voted the same way. Only roll-call votes in which both "
                                    + "groups had a clear majority are counted (votes in total: "))
                    .append(ag.totalVotesConsidered()).append(").</p><ul>");
            var f = ag.factions();
            for (int i = 0; i < f.size(); i++) {
                for (int j = i + 1; j < f.size(); j++) {
                    Double v = cell(ag.matrix(), i, j);
                    if (v == null) continue;
                    Integer n = ag.support() == null ? null : intCell(ag.support(), i, j);
                    b.append("<li>").append(esc(faction(f.get(i).shortName(), l))).append(l.t("", " и ", " and "))
                            .append(esc(faction(f.get(j).shortName(), l))).append(": ").append(Math.round(v * 100)).append('%')
                            .append(n != null ? " (" + l.t("", "голосований: ", "votes: ") + n + ")" : "").append("</li>");
                }
            }
            b.append("</ul></section>");
        }

        var disc = d.discipline();
        if (disc != null && disc.items() != null && !disc.items().isEmpty()) {
            b.append("<section><h2>").append(l.t("", "II. Кто голосует иначе, чем его фракция",
                            "II. Who votes differently from their group")).append("</h2><p>")
                    .append(l.t("", "Депутаты (" + disc.items().size() + "), чей голос чаще всего расходился с явным "
                                    + "большинством их фракции, по доле таких голосов. Учитываются поимённые голосования, в "
                                    + "которых у фракции было явное большинство; голоса за то время, когда депутат не входил во "
                                    + "фракцию, не учитываются. Порядок отражает только величину доли: голос, отличный от "
                                    + "большинства фракции, сам по себе не хорош и не плох.",
                            "The " + disc.items().size() + " MPs whose vote most often differed from the clear majority of "
                                    + "their group, ordered by the share of such votes. Roll-call votes in which the group had a "
                                    + "clear majority are counted; votes from periods when the MP was not in the group are not. "
                                    + "The order reflects only the size of the share: a vote that differs from the group "
                                    + "majority is neither good nor bad in itself."))
                    .append("</p><ol>");
            for (var it : disc.items()) {
                b.append("<li>").append(link(l.url("/politicians/" + it.memberSlug()), esc(it.memberName())))
                        .append(it.factionShortName() != null ? " (" + esc(faction(it.factionShortName(), l)) + ")" : "")
                        .append(": ").append(pct(it.deviationRate(), loc)).append(" (")
                        .append(l.t("", "голосований иначе, чем большинство фракции: " + it.deviations() + " из " + it.eligible(),
                                "differed from the group majority in " + it.deviations() + " of " + it.eligible() + " votes"))
                        .append(")</li>");
            }
            b.append("</ol></section>");
        }

        var flow = d.flow();
        if (flow != null && flow.nodes() != null && !flow.nodes().isEmpty()) {
            b.append("<section><h2>").append(l.t("", "III. Где законопроекты останавливаются: путь законопроектов",
                            "III. Where bills stop: the flow of bills")).append("</h2><p>")
                    .append(l.t("", "Всего законопроектов: ", "Bills in total: ")).append(flow.totalBills()).append(". ")
                    .append(l.t("", "Сколько законопроектов дошло до каждого этапа:", "How many bills reached each stage:"))
                    .append("</p><ul>");
            for (var n : flow.nodes()) {
                if (n.count() <= 0) continue;
                b.append(li(esc(tr(FLOW_NODE, n.id(), n.label(), l)) + ": " + n.count()));
            }
            b.append("</ul></section>");
        }

        var vel = d.velocity();
        if (vel != null && vel.totalAdopted() > 0) {
            b.append("<section><h2>").append(l.t("", "VII. Как быстро принимаются законопроекты", "VII. How fast bills pass"))
                    .append("</h2><p>")
                    .append(l.t("", "Дни от внесения законопроекта до его принятия, по принятым законопроектам (",
                            "Days from a bill's initiation to its adoption, based on adopted bills ("))
                    .append(vel.totalAdopted()).append(l.t("", "): медиана ", "): median ")).append(vel.medianDays()).append(days)
                    .append(l.t("", ", 90-й процентиль ", ", 90th percentile ")).append(vel.p90Days()).append(days)
                    .append(l.t("", ", самый быстрый ", ", fastest ")).append(vel.fastestDays()).append(days)
                    .append(l.t("", ", самый долгий ", ", slowest ")).append(vel.slowestDays())
                    .append(l.t("", " дн.</p>", " days.</p>"));
            if (vel.buckets() != null && !vel.buckets().isEmpty()) {
                b.append("<ul>");
                for (var bu : vel.buckets()) b.append(li(esc(tr(VELOCITY, bu.label(), bu.label(), l)) + ": " + bu.count()));
                b.append("</ul>");
            }
            b.append("</section>");
        }

        var night = d.night();
        if (night != null && night.totalVotes() > 0) {
            String share = night.nightVotes() + " (" + pct(night.nightRatio(), loc) + ")";
            b.append("<section><h2>").append(l.t("", "X. Ночные голосования", "X. Night votes")).append("</h2><p>")
                    .append(l.t("",
                            "Обычные заседания Рийгикогу проходят днём. Всего поимённых голосований: " + night.totalVotes()
                            + ". До " + night.windowStartHour() + ":00 или после " + night.windowEndHour() + ":00 прошли "
                            + share + ", из них между 22:00 и 06:00: " + night.lateNightVotes() + "; в выходные: "
                            + night.weekendVotes() + ". Само по себе это не означает, что что-то не так.",
                            "Regular sittings of the Riigikogu are held during the day. Of " + night.totalVotes()
                            + " roll-call votes in total, " + share + " took place before " + night.windowStartHour()
                            + ":00 or after " + night.windowEndHour() + ":00; of these, " + night.lateNightVotes()
                            + " between 22:00 and 06:00. At weekends: " + night.weekendVotes()
                            + ". This alone does not mean anything was wrong."))
                    .append("</p>");
            if (night.items() != null && !night.items().isEmpty()) {
                b.append("<ul>");
                for (var it : night.items().subList(0, Math.min(10, night.items().size()))) {
                    b.append("<li><a href=\"").append(esc(l.url("/votes/" + it.voteId()))).append("\">")
                            .append(esc(it.description() != null ? it.description() : "Hääletus")).append("</a>");
                    if (it.linkedBillTitle() != null) b.append(": ").append(esc(it.linkedBillTitle()));
                    b.append(" (").append(esc(localStamp(it.startedAt()))).append(l.t("", ", за ", ", for ")).append(it.forCount())
                            .append(l.t("", ", против ", ", against ")).append(it.againstCount()).append(")</li>");
                }
                b.append("</ul>");
            }
            b.append("</section>");
        }

        var act = d.activity();
        if (act != null && act.items() != null && !act.items().isEmpty()) {
            var ranked = act.items().stream()
                    .sorted((x, y) -> Integer.compare(y.speeches(), x.speeches())).limit(15).toList();
            b.append("<section><h2>").append(l.t("", "XI. Самые активные депутаты", "XI. The most active MPs")).append("</h2><p>")
                    .append(l.t("", "Выступления и вопросы по стенограммам пленарных заседаний, а также интерпелляции и "
                                    + "письменные вопросы за текущий созыв. 15 депутатов, которые выступали чаще всех. Цифры "
                                    + "отражают объём активности, а не её содержание.",
                            "Speeches and questions from the plenary stenograms, plus interpellations and written questions "
                                    + "in the current term. The 15 MPs who spoke most often. The figures reflect the volume of "
                                    + "activity, not its content."))
                    .append("</p><ol>");
            for (var m : ranked) {
                b.append("<li>").append(link(l.url("/politicians/" + m.memberSlug()), esc(m.memberName())))
                        .append(m.factionShortName() != null ? " (" + esc(faction(m.factionShortName(), l)) + ")" : "")
                        .append(": ").append(l.t("", "выступления ", "speeches ")).append(m.speeches())
                        .append(l.t("", ", вопросы ", ", questions ")).append(m.questions())
                        .append(l.t("", ", интерпелляции ", ", interpellations ")).append(m.interpellations())
                        .append(l.t("", ", письменные вопросы ", ", written questions ")).append(m.writtenQuestions())
                        .append("</li>");
            }
            b.append("</ol></section>");
        }

        var el = d.elections();
        if (el != null && el.members() != null && !el.members().isEmpty()) {
            b.append("<section><h2>").append(l.t("", "XII. У кого больше всего личных голосов", "XII. Who has the most personal votes"))
                    .append("</h2><p>")
                    .append(l.t("", "Действующие депутаты по числу личных голосов на выборах в Рийгикогу 2023 года (первые 15). "
                                    + "Замещающие члены, которые сами не были избраны, не показаны.",
                            "Sitting MPs by the personal votes they received in the 2023 Riigikogu election (top 15). "
                                    + "Substitute members who were not elected themselves are not shown."))
                    .append("</p><ol>");
            for (var m : el.members().subList(0, Math.min(15, el.members().size()))) {
                b.append("<li>").append(link(l.url("/politicians/" + m.memberSlug()), esc(m.memberName())))
                        .append(m.partyName() != null ? " (" + esc(m.partyName()) + ")" : "")
                        .append(": ").append(l.t("", "голосов ", "votes ")).append(m.personalVotes())
                        .append(m.mandateType() != null ? ", " + esc(tr(MANDATE, m.mandateType(), m.mandateType(), l)) : "")
                        .append("</li>");
            }
            b.append("</ol>");
            if (el.mandates() != null && !el.mandates().isEmpty()) {
                List<String> parts = new ArrayList<>();
                for (var mc : el.mandates()) parts.add(esc(tr(MANDATE, mc.mandateType(), mc.mandateType(), l)) + " " + mc.count());
                b.append("<p>").append(l.t("", "Типы мандатов: ", "Mandate types: ")).append(String.join(", ", parts)).append(".</p>");
            }
            b.append("</section>");
        }

        var fin = d.finance();
        if (fin != null && fin.parties() != null && !fin.parties().isEmpty()) {
            b.append("<section><h2>").append(l.t("", "XIII. Как финансируются партии", "XIII. How parties are funded"))
                    .append("</h2><p>")
                    .append(l.t("", "Задекларированные доходы парламентских партий с " + fin.sinceYear() + " года по источникам, "
                                    + "по данным реестра Комиссии по надзору за финансированием партий (ERJK). Суммы в евро, "
                                    + "как они указаны в отчётах.",
                            "Declared income of the parliamentary parties since " + fin.sinceYear() + " by source, from the "
                                    + "register of the Political Parties Financing Surveillance Committee (ERJK). Amounts in "
                                    + "euros, as declared in the reports."))
                    .append("</p><ul>");
            for (var p : fin.parties()) {
                b.append("<li>").append(esc(p.partyName())).append(l.t("", ": всего ", ": total ")).append(p.total()).append(" €");
                if (p.buckets() != null && !p.buckets().isEmpty()) {
                    List<String> parts = new ArrayList<>();
                    for (var bu : p.buckets()) {
                        if (bu.amount() > 0) parts.add(tr(FINANCE, bu.key(), bu.key(), l) + " " + bu.amount() + " €");
                    }
                    b.append(" (").append(String.join(", ", parts)).append(')');
                }
                b.append("</li>");
            }
            b.append("</ul></section>");
        }

        var fu = d.funnel();
        if (fu != null && fu.steps() != null && !fu.steps().isEmpty()) {
            b.append("<section><h2>").append(l.t("", "XV. Что происходит с коллективными обращениями",
                            "XV. What happens to collective addresses")).append("</h2><p>")
                    .append(l.t("", "Каждое коллективное обращение, поданное в Рийгикогу через Rahvaalgatus.ee, от первого "
                                    + "черновика до итогового решения.",
                            "Every collective address submitted to the Riigikogu through Rahvaalgatus.ee, from the first "
                                    + "draft to the final decision."))
                    .append("</p><ul>");
            for (var st : fu.steps()) b.append(li(esc(tr(FUNNEL, st.key(), st.key(), l)) + ": " + st.count()));
            b.append("</ul>");
            if (fu.decisions() != null && !fu.decisions().isEmpty()) {
                List<String> parts = new ArrayList<>();
                for (var dc : fu.decisions()) parts.add(esc(tr(DECISION, dc.decision(), dc.decision(), l)) + " " + dc.count());
                b.append("<p>").append(l.t("", "Решения: ", "Decisions: ")).append(String.join(", ", parts)).append(".</p>");
            }
            if (fu.reachedThresholdButNeverSent() > 0) {
                b.append("<p>").append(l.t("", "Собрали необходимые 1000 подписей, но так и не были отправлены в Рийгикогу: ",
                        "Collected the required 1,000 signatures but were never sent to the Riigikogu: "))
                        .append(fu.reachedThresholdButNeverSent()).append(".</p>");
            }
            if (fu.sentBelowThreshold() > 0) {
                b.append("<p>").append(l.t("", "Отправлены в Рийгикогу, хотя, по данным, порог подписей не был достигнут: ",
                        "Sent to the Riigikogu although, according to the data, the signature threshold was not reached: "))
                        .append(fu.sentBelowThreshold()).append(".</p>");
            }
            if (fu.medianDaysToDecision() != null) {
                b.append("<p>").append(l.t("", "Медиана до решения: ", "Median time to decision: "))
                        .append(Math.round(fu.medianDaysToDecision())).append(days)
                        .append(" (n = ").append(fu.medianSampleSize()).append(").</p>");
            }
            b.append("</section>");
        }

        b.append("<p>").append(l.t("",
                "Только в интерактивном виде на странице: IV присутствие по заседаниям, V время голосований по дням недели "
                + "и часам, VI темы законопроектов, VIII положение депутатов по результатам голосований, IX сеть совместно "
                + "внесённых законопроектов.",
                "Interactive only, on the page: IV attendance by sitting, V timing of votes by weekday and hour, VI bill "
                + "topics, VIII where MPs stand based on their votes, IX the network of co-sponsored bills."))
                .append("</p></article>");

        return new CrawlerContent.Page(l.t("", "Аналитика", "Analytics") + " — Riigiluup",
                l.t("", "Аналитика Рийгикогу по открытым данным: совпадение позиций фракций, скорость ответов министров, путь "
                                + "законопроектов, ночные голосования, активность, выборы и финансирование партий.",
                        "Riigikogu analytics from open data: agreement between groups, how quickly ministers answer, the flow "
                                + "of bills, night votes, activity, elections and party finance."),
                wrap(b, l), null);
    }

    // ---------------------------------------------------------------- vote

    static CrawlerContent.Page vote(VoteDetailDto v, CrawlerLang l) {
        String motion = v.description() != null ? v.description() : "Nimeline hääletus";
        boolean attendance = "ATTENDANCE_CHECK".equals(v.type());
        String billTitle = v.linkedBill() != null ? v.linkedBill().title() : null;
        String billLabel = billTitle == null ? null
                : (v.linkedBill().mark() != null ? v.linkedBill().mark() + ": " : "") + billTitle;
        String when = v.startedAt() != null ? DATE_TIME.format(v.startedAt().atZone(TALLINN)) : null;
        String day = v.startedAt() != null ? DATE.format(v.startedAt().atZone(TALLINN)) : null;
        String title = (billLabel != null ? billLabel + ". " : "") + motion + (day != null ? " " + day : "");
        String sourceUrl = v.riigikoguPageUrl() != null ? v.riigikoguPageUrl() : v.sourceUrl();
        // Same partition as the Estonian page (frontend lib/voteTally): it sums to the seat count.
        int abstained = v.resultNeutral();
        int didNotVote = Math.max(0, v.resultPresent() - v.resultInFavor() - v.resultAgainst() - v.resultNeutral());

        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>").append(esc(motion)).append("</h1><p>")
                .append(attendance
                        ? l.t("", "Проверка присутствия на пленарном заседании Рийгикогу", "Attendance check in the plenary of the Riigikogu")
                        : l.t("", "Поимённое голосование на пленарном заседании Рийгикогу", "Roll-call vote in the plenary of the Riigikogu"));
        if (when != null) b.append(", ").append(when);
        if (v.sittingTitle() != null) b.append(" (").append(esc(v.sittingTitle())).append(')');
        b.append(".</p><ul>");
        String tally = attendance
                ? l.t("", "Присутствовали: ", "Present: ") + v.resultPresent() + l.t("", "; отсутствовали: ", "; absent: ") + v.resultAbsent()
                : l.t("", "За: ", "For: ") + v.resultInFavor() + l.t("", "; против: ", "; against: ") + v.resultAgainst()
                        + l.t("", "; воздержались: ", "; abstained: ") + abstained
                        + l.t("", "; не голосовали: ", "; did not vote: ") + didNotVote
                        + l.t("", "; отсутствовали: ", "; absent: ") + v.resultAbsent();
        b.append(li(tally));
        if (billTitle != null) {
            b.append("<li>").append(l.t("", "Законопроект: ", "Bill: "))
                    .append(link(l.url("/legislation/" + v.linkedBill().id()), esc(billLabel))).append("</li>");
        }
        b.append("</ul>");
        if (!attendance && v.factionBreakdowns() != null && !v.factionBreakdowns().isEmpty()) {
            b.append("<h2>").append(l.t("", "По фракциям", "By parliamentary group")).append("</h2><ul>");
            for (var f : v.factionBreakdowns()) {
                b.append(li(esc(faction(f.factionName(), l)) + ": " + l.t("", "за ", "for ") + f.inFavor()
                        + l.t("", ", против ", ", against ") + f.against() + l.t("", ", воздержались ", ", abstained ") + f.abstained()));
            }
            b.append("</ul>");
        }
        b.append(source(sourceUrl, l.t("", "Источник: голосование на сайте Рийгикогу, ", "Source: the vote on the Riigikogu website, ")));
        b.append("</article>");
        String desc = title + ": " + tally.toLowerCase(Locale.ROOT) + ".";
        return new CrawlerContent.Page(title + " — Riigiluup", desc, wrap(b, l), null);
    }

    // ---------------------------------------------------------------- bill

    private static final Map<String, String[]> STAGE_STATUS = Map.of(
            "ALGATATUD", new String[]{"внесён", "introduced"},
            "MENETLUSSE_VOETUD", new String[]{"принят к рассмотрению", "accepted for procedure"},
            "LOPETATUD", new String[]{"завершён", "concluded"},
            "SAADETUD_VABARIIGI_PRESIDENDILE", new String[]{"направлен Президенту Республики", "sent to the President"},
            "VALJAKUULUTATUD", new String[]{"провозглашён", "promulgated"},
            "AVALDATUD_RIIGITEATAJAS", new String[]{"опубликован в Riigi Teataja", "published in Riigi Teataja"},
            "TAGASI_LYKATUD", new String[]{"отклонён", "rejected"},
            "TAGASI_LUKATUD", new String[]{"отклонён", "rejected"},
            "TAGASI_VOETUD", new String[]{"отозван", "withdrawn"});

    static CrawlerContent.Page legislation(LegislationDetailDto d, CrawlerLang l) {
        String title = d.title() != null ? d.title() : "Eelnõu";
        String mark = d.mark() != null ? d.mark() + (d.draftTypeCode() != null ? " " + d.draftTypeCode() : "") : null;
        String type = "SE".equals(d.draftTypeCode()) ? l.t("", "Законопроект", "Bill")
                : "OE".equals(d.draftTypeCode()) ? l.t("", "Проект постановления Рийгикогу", "Draft resolution of the Riigikogu")
                : l.t("", "Проект", "Draft");
        String status = l == CrawlerLang.RU ? CrawlerContent.statusRu(d) : CrawlerContent.statusEn(d);
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>").append(esc(title)).append("</h1><p>")
                .append(type);
        if (mark != null) b.append(' ').append(esc(mark));
        if (d.membership() != null) {
            b.append(" (").append(l.t("", CrawlerContent.roman(d.membership()) + " созыв Рийгикогу",
                    CrawlerContent.roman(d.membership()) + " Riigikogu")).append(')');
        }
        if (d.initiatedDate() != null) b.append(l.t("", ", внесён ", ", initiated ")).append(DATE.format(d.initiatedDate()));
        b.append(". ").append(l.t("", "Статус: ", "Status: ")).append(esc(status)).append(".</p><ul>");
        if (d.sponsors() != null && !d.sponsors().isEmpty()) {
            List<String> sp = d.sponsors().stream().map(LegislationDetailDto.SponsorDto::displayName)
                    .filter(n -> n != null && !n.isBlank()).distinct().toList();
            if (!sp.isEmpty()) b.append(li(l.t("", "Инициаторы: ", "Sponsors: ") + esc(String.join(", ", sp))));
        }
        if (d.leadingCommitteeName() != null) b.append(li(l.t("", "Ведущая комиссия: ", "Lead committee: ") + esc(d.leadingCommitteeName())));
        if (d.acceptedDate() != null) b.append(li(l.t("", "Принят: ", "Adopted: ") + DATE.format(d.acceptedDate())));
        if (d.rtPublished() != null) b.append(li(l.t("", "Опубликован в Riigi Teataja: ", "Published in Riigi Teataja: ") + DATE.format(d.rtPublished())));
        b.append("</ul>");
        if (d.stages() != null && !d.stages().isEmpty()) {
            b.append("<h2>").append(l.t("", "Ход рассмотрения", "Proceedings")).append("</h2><ul>");
            for (var st : d.stages()) {
                String[] r = CrawlerContent.READING.get(st.readingCode());
                String label = r != null ? (l == CrawlerLang.RU ? r[2] : r[1]) : st.readingCode();
                if (label == null) continue;
                String stStatus = st.statusCode() != null ? tr(STAGE_STATUS, st.statusCode(), null, l) : null;
                b.append(li(esc(label) + (stStatus != null ? " (" + stStatus + ")" : "")
                        + (st.occurredAt() != null ? ": " + DATE.format(st.occurredAt().atZone(TALLINN)) : "")));
            }
            b.append("</ul>");
        }
        if (d.votes() != null && !d.votes().isEmpty()) {
            b.append("<h2>").append(l.t("", "Голосования", "Votes")).append("</h2><ul>");
            for (var v : d.votes()) {
                b.append("<li>").append(link(l.url("/votes/" + v.id()), esc(v.description() != null ? v.description() : "Hääletus")))
                        .append(v.startedAt() != null ? " (" + DATE.format(v.startedAt().atZone(TALLINN)) + ")" : "")
                        .append(l.t("", ": за ", ": for ")).append(v.resultInFavor())
                        .append(l.t("", ", против ", ", against ")).append(v.resultAgainst())
                        .append(l.t("", ", воздержались ", ", abstained ")).append(v.resultAbstained()).append("</li>");
            }
            b.append("</ul>");
        }
        b.append(source(d.riigikoguPageUrl(), l.t("", "Источник: страница законопроекта на сайте Рийгикогу, ",
                "Source: the bill's page on the Riigikogu website, ")));
        b.append("</article>");

        String desc = (mark != null ? mark + ": " : "") + title
                + (d.initiatedDate() != null ? l.t("", ". Внесён ", ". Initiated ") + DATE.format(d.initiatedDate()) : "")
                + ". " + capitalize(status) + l.t("", ". Ход рассмотрения и голосования по открытым данным Рийгикогу.",
                ". Proceedings and votes from the Riigikogu's open data.");
        StringBuilder ld = new StringBuilder("{\"@context\":\"https://schema.org\",\"@type\":\"Legislation\"");
        ld.append(",\"name\":").append(js(title)).append(",\"url\":").append(js(l.url("/legislation/" + d.id())));
        if (mark != null) ld.append(",\"legislationIdentifier\":").append(js(mark));
        if (d.initiatedDate() != null) ld.append(",\"legislationDate\":").append(js(d.initiatedDate().toString()));
        ld.append(",\"legislationJurisdiction\":\"EE\"");
        if ("ADOPTED".equals(d.phase())) {
            ld.append(",\"legislationPassedBy\":{\"@type\":\"GovernmentOrganization\",\"name\":\"Riigikogu\"}");
        }
        if (d.riigikoguPageUrl() != null) ld.append(",\"sameAs\":").append(js(d.riigikoguPageUrl()));
        ld.append('}');
        return new CrawlerContent.Page(title + " — Riigiluup", desc, wrap(b, l), ld.toString());
    }

    // ---------------------------------------------------------------- initiative, committee, group

    static CrawlerContent.Page initiative(com.riigiluup.initiative.Initiative i, CrawlerLang l) {
        String title = i.getTitle() != null ? i.getTitle() : l.t("", "Коллективное обращение", "Collective address");
        String published = i.getPublishedAt() != null ? DATE.format(i.getPublishedAt().atZone(TALLINN)) : null;
        String src = i.getUuid() != null ? "https://rahvaalgatus.ee/initiatives/" + i.getUuid() : null;
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>").append(esc(title)).append("</h1><p>")
                .append(l.t("", "Коллективное обращение в Рийгикогу", "Collective address to the Riigikogu"))
                .append(published != null ? l.t("", ", опубликовано ", ", published ") + published : "").append(".</p><ul>");
        if (i.getAuthors() != null && !i.getAuthors().isBlank()) b.append(li(l.t("", "Инициаторы: ", "Initiators: ") + esc(i.getAuthors())));
        if (i.getSignatureCount() != null) b.append(li(l.t("", "Подписей: ", "Signatures: ") + i.getSignatureCount()));
        if (i.getSentToParliamentAt() != null) {
            b.append(li(l.t("", "Передано в Рийгикогу: ", "Handed over to the Riigikogu: ")
                    + DATE.format(i.getSentToParliamentAt().atZone(TALLINN))));
        }
        b.append("</ul>");
        b.append(source(src, l.t("", "Источник: обращение на сайте rahvaalgatus.ee, ", "Source: the address on rahvaalgatus.ee, ")));
        b.append("</article>");
        String desc = title + (i.getSignatureCount() != null ? l.t("", ". Подписей: ", ". Signatures: ") + i.getSignatureCount() : "")
                + l.t("", ". Коллективное обращение в Рийгикогу.", ". Collective address to the Riigikogu.");
        return new CrawlerContent.Page(title + " — Riigiluup", desc, wrap(b, l), null);
    }

    static CrawlerContent.Page committee(com.riigiluup.committee.CommitteeDto.Detail c, CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>").append(esc(c.name())).append("</h1><p>")
                .append(l.t("", "Комиссия Рийгикогу", "A committee of the Riigikogu"))
                .append(c.members() != null ? l.t("", ". Членов: ", ". Members: ") + c.members().size() : "").append(".</p>");
        if (c.members() != null && !c.members().isEmpty()) {
            b.append("<h2>").append(l.t("", "Члены", "Members")).append("</h2><ul>");
            for (var m : c.members()) {
                String role = "CHAIR".equals(m.role()) ? l.t("", "председатель", "chair")
                        : "VICE_CHAIR".equals(m.role()) ? l.t("", "заместитель председателя", "vice-chair") : null;
                b.append("<li>").append(m.slug() != null ? link(l.url("/politicians/" + m.slug()), esc(m.name())) : esc(m.name()))
                        .append(role != null ? ", " + role : "")
                        .append(m.factionName() != null ? " (" + esc(faction(m.factionName(), l)) + ")" : "").append("</li>");
            }
            b.append("</ul>");
        }
        if (c.ledBills() != null && c.ledBills().recent() != null && !c.ledBills().recent().isEmpty()) {
            b.append("<h2>").append(l.t("", "Законопроекты, которые комиссия ведёт как ведущая (всего: ",
                    "Bills handled as the lead committee (total: ")).append(c.ledBills().total()).append(")</h2><ul>");
            for (var r : c.ledBills().recent()) {
                b.append("<li>").append(link(l.url("/legislation/" + r.id()),
                        (r.mark() != null ? r.mark() + ": " : "") + esc(r.title()))).append("</li>");
            }
            b.append("</ul>");
        }
        b.append("</article>");
        return new CrawlerContent.Page(c.name() + " — Riigiluup", c.name() + l.t("",
                ": члены комиссии Рийгикогу и законопроекты, которые она ведёт.",
                ": members of this Riigikogu committee and the bills it leads."), wrap(b, l), null);
    }

    private static String groupKind(String category, CrawlerLang l) {
        return switch (category == null ? "" : category) {
            case "FRIENDSHIP" -> l.t("", "Парламентская группа дружбы", "Parliamentary friendship group");
            case "DELEGATION" -> l.t("", "Делегация Рийгикогу", "Riigikogu delegation");
            case "SUPPORT" -> l.t("", "Группа поддержки", "Support group");
            default -> l.t("", "Объединение депутатов Рийгикогу", "Riigikogu association");
        };
    }

    static CrawlerContent.Page group(com.riigiluup.group.GroupDirectoryDto.Detail g, CrawlerLang l) {
        String kind = groupKind(g.category(), l);
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>").append(esc(g.name())).append("</h1><p>")
                .append(kind).append(g.members() != null ? l.t("", ". Членов: ", ". Members: ") + g.members().size() : "").append(".</p>");
        if (g.members() != null && !g.members().isEmpty()) {
            b.append("<ul>");
            for (var m : g.members()) {
                b.append("<li>").append(m.slug() != null ? link(l.url("/politicians/" + m.slug()), esc(m.name())) : esc(m.name()))
                        .append(m.factionName() != null ? " (" + esc(faction(m.factionName(), l)) + ")" : "").append("</li>");
            }
            b.append("</ul>");
        }
        b.append("</article>");
        return new CrawlerContent.Page(g.name() + " — Riigiluup", g.name() + ": " + kind.toLowerCase(Locale.ROOT)
                + l.t("", ", члены.", ", members."), wrap(b, l), null);
    }

    // ---------------------------------------------------------------- remaining hubs

    static CrawlerContent.Page billsList(List<CrawlerContent.BillLink> bills, CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Законопроекты", "Bills")).append("</h1><p>")
                .append(l.t("", "Законопроекты, которые рассматривает и рассматривал Рийгикогу: инициаторы, ход рассмотрения, "
                                + "голосования и публикация в Riigi Teataja.",
                        "Bills in the Riigikogu, current and past: sponsors, proceedings, votes and publication in the "
                                + "State Gazette (Riigi Teataja)."))
                .append("</p>");
        appendBills(b, l.t("", "Последние внесённые", "Most recently initiated"), bills, bills.size(), l);
        b.append("</article>");
        return new CrawlerContent.Page(l.t("", "Законопроекты", "Bills") + " — Riigiluup",
                l.t("", "Законопроекты Рийгикогу: инициаторы, ход рассмотрения и голосования.",
                        "Bills in the Riigikogu: sponsors, proceedings and votes."), wrap(b, l), null);
    }

    static CrawlerContent.Page votesList(List<CrawlerContent.VoteLink> votes, CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Голосования", "Votes")).append("</h1><p>")
                .append(l.t("", "Поимённые голосования на пленарных заседаниях Рийгикогу: результат и выбор каждого депутата, "
                                + "по фракциям.",
                        "Roll-call votes in the plenary of the Riigikogu: the result and each MP's choice, by parliamentary group."))
                .append("</p>");
        appendVotes(b, l.t("", "Последние голосования", "Latest votes"), votes, votes.size(), l);
        b.append("</article>");
        return new CrawlerContent.Page(l.t("", "Голосования", "Votes") + " — Riigiluup",
                l.t("", "Поимённые голосования Рийгикогу: результат и выбор каждого депутата.",
                        "Roll-call votes in the Riigikogu: the result and each MP's choice."), wrap(b, l), null);
    }

    static CrawlerContent.Page committeesList(List<com.riigiluup.committee.CommitteeDto.ListItem> items, CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Комиссии Рийгикогу", "Committees of the Riigikogu")).append("</h1><p>")
                .append(l.t("", "Постоянные и специальные комиссии Рийгикогу: члены и законопроекты, которые комиссия ведёт.",
                        "Standing and special committees of the Riigikogu: members and the bills each leads."))
                .append("</p><ul>");
        for (var c : items) {
            b.append("<li>").append(link(l.url("/committees/" + c.externalId()), esc(c.name()))).append(": ")
                    .append(l.t("", "членов ", "members ")).append(c.memberCount())
                    .append(l.t("", ", законопроектов как ведущая ", ", bills led ")).append(c.ledBillCount()).append("</li>");
        }
        b.append("</ul></article>");
        return new CrawlerContent.Page(l.t("", "Комиссии", "Committees") + " — Riigiluup",
                l.t("", "Комиссии Рийгикогу: члены и законопроекты, которые они ведут.",
                        "Committees of the Riigikogu: members and the bills they lead."), wrap(b, l), null);
    }

    static CrawlerContent.Page groupsList(List<com.riigiluup.group.GroupDirectoryDto.ListItem> items, CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Группы дружбы, группы поддержки и делегации", "Friendship groups, support groups and delegations"))
                .append("</h1><p>")
                .append(l.t("", "Парламентские группы дружбы, группы поддержки и международные делегации депутатов Рийгикогу "
                                + "и их члены.",
                        "Parliamentary friendship groups, support groups and international delegations of members of the "
                                + "Riigikogu, and who is in them."))
                .append("</p><ul>");
        for (var g : items) {
            b.append("<li>").append(link(l.url("/groups/" + g.externalId()), esc(g.name())))
                    .append(" (").append(l.t("", "членов: ", "members: ")).append(g.memberCount()).append(")</li>");
        }
        b.append("</ul></article>");
        return new CrawlerContent.Page(l.t("", "Группы", "Groups") + " — Riigiluup",
                l.t("", "Группы дружбы, группы поддержки и делегации Рийгикогу.",
                        "Friendship groups, support groups and delegations of the Riigikogu."), wrap(b, l), null);
    }

    static CrawlerContent.Page initiativesList(List<com.riigiluup.initiative.Initiative> items, CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Коллективные обращения", "Collective addresses")).append("</h1><p>")
                .append(l.t("", "Коллективные обращения в Рийгикогу через Rahvaalgatus.ee: подписи, рассмотрение и решение. "
                                + "Ниже последние опубликованные обращения.",
                        "Collective addresses to the Riigikogu submitted through Rahvaalgatus.ee: signatures, proceedings "
                                + "and decision. Below are the most recently published ones."))
                .append("</p><ul>");
        for (var i : items) {
            b.append("<li>").append(link(l.url("/initiatives/" + i.getId()), esc(i.getTitle() != null ? i.getTitle() : "Pöördumine")))
                    .append(i.getSignatureCount() != null ? " (" + l.t("", "подписей: ", "signatures: ") + i.getSignatureCount() + ")" : "")
                    .append("</li>");
        }
        b.append("</ul></article>");
        return new CrawlerContent.Page(l.t("", "Обращения", "Collective addresses") + " — Riigiluup",
                l.t("", "Коллективные обращения в Рийгикогу и их рассмотрение.",
                        "Collective addresses to the Riigikogu and how they were handled."), wrap(b, l), null);
    }

    static CrawlerContent.Page speechesPage(CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Выступления на пленарных заседаниях", "Plenary speeches")).append("</h1><p>")
                .append(l.t("", "Стенограммы пленарных заседаний Рийгикогу с начала XV созыва (апрель 2023) с поиском по слову, "
                                + "депутату и законопроекту. Каждое выступление связано с заседанием и обсуждаемым законопроектом "
                                + "и ведёт к официальной стенограмме. Новые стенограммы появляются в течение нескольких часов после "
                                + "публикации.",
                        "Stenograms of the Riigikogu's plenary sittings since the start of the XV Riigikogu (April 2023), "
                                + "searchable by word, MP and bill. Each speech is linked to its sitting and to the bill under "
                                + "debate, and to the official stenogram. New stenograms appear within a few hours of publication."))
                .append("</p><p>")
                .append(l.t("", "Выступления депутата есть в его профиле: ", "An MP's speeches are on their profile: "))
                .append(link(l.url("/politicians"), l.t("", "все депутаты", "all MPs"))).append(". ")
                .append(l.t("", "Обсуждение законопроекта есть на его странице: ", "The debate on a bill is on the bill's page: "))
                .append(link(l.url("/legislation"), l.t("", "законопроекты", "bills"))).append(".</p></article>");
        return new CrawlerContent.Page(l.t("", "Выступления", "Speeches") + " — Riigiluup",
                l.t("", "Стенограммы пленарных заседаний Рийгикогу с 2023 года: поиск по слову, депутату и законопроекту.",
                        "Plenary stenograms of the Riigikogu since 2023: search by word, MP and bill."), wrap(b, l), null);
    }

    static CrawlerContent.Page comparePage(CrawlerLang l) {
        StringBuilder b = new StringBuilder("<article lang=\"").append(l.code).append("\"><h1>")
                .append(l.t("", "Сравнение депутатов и партий", "Comparing MPs and parties")).append("</h1><p>")
                .append(l.t("", "Сопоставление двух депутатов или двух партий по поимённым голосованиям: как часто они голосовали "
                                + "одинаково, как часто по-разному и в каких недавних голосованиях их выбор разошёлся. Каждое "
                                + "голосование ведёт к официальным данным Рийгикогу.",
                        "Two MPs or two parties side by side, based on roll-call votes: how often they voted the same way, "
                                + "how often differently, and in which recent votes their choices diverged. Every vote links to "
                                + "the Riigikogu's official data."))
                .append("</p><p>").append(link(l.url("/politicians"), l.t("", "Все депутаты", "All MPs"))).append(" · ")
                .append(link(l.url("/methodology/agreement"), l.t("", "Как считается совпадение", "How agreement is calculated")))
                .append("</p></article>");
        return new CrawlerContent.Page(l.t("", "Сравнение", "Comparison") + " — Riigiluup",
                l.t("", "Сравнение двух депутатов или партий по поимённым голосованиям Рийгикогу.",
                        "Two MPs or parties compared by their roll-call votes in the Riigikogu."), wrap(b, l), null);
    }
}
