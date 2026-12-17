package local.dms.service;

import local.dms.domain.dto.CalendarSettings;
import local.dms.domain.entity.CalendarEntry;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Component
class GoogleHolidays {
    private static final String URL =
            "https://www.googleapis.com/calendar/v3/calendars/id.indonesian%23holiday%40group.v.calendar.google.com/events";
    private final String key;
    private final JsonMapper json;

    public GoogleHolidays(@Value("${GOOGLE_API_KEY:}") String key, JsonMapper json) {
        this.key = key;
        this.json = json;
    }

    boolean enabled() {
        return !key.isBlank();
    }

    Instant now() {
        return Instant.now();
    }

    record Result(List<CalendarEntry> entries, String status) {}

    private LocalDate start, end;
    private Instant refresh = Instant.MIN;
    private Result cached;

    synchronized Result holidays(CalendarSettings config) {
        if (!enabled()) return new Result(List.of(), "unavailable");
        boolean samePeriod = config.start().equals(start) && config.end().equals(end);
        if (samePeriod && now().isBefore(refresh)) return cached;
        try {
            cached = new Result(List.copyOf(fetch(config)), "ready");
            refresh = now().plus(Duration.ofHours(1));
        } catch (ResponseStatusException failure) {
            cached =
                    samePeriod && !cached.status().equals("unavailable")
                            ? new Result(cached.entries(), "stale")
                            : new Result(List.of(), "unavailable");
            refresh = now().plusSeconds(60);
        }
        start = config.start();
        end = config.end();
        return cached;
    }

    static List<CalendarEntry> parse(JsonNode page) {
        if (!page.path("items").isArray()) throw new IllegalArgumentException();
        var entries = new ArrayList<CalendarEntry>();
        for (var item : page.path("items")) {
            if ("cancelled".equals(item.path("status").asString(""))
                    || !item.path("start").has("date")) continue;
            LocalDate start = LocalDate.parse(item.path("start").path("date").asString());
            LocalDate end = LocalDate.parse(item.path("end").path("date").asString()).minusDays(1);
            entries.add(
                    CalendarEntry.generated(
                            start, end, "libur", item.path("summary").asString("Holiday")));
        }
        return entries;
    }

    List<CalendarEntry> fetch(CalendarSettings config) {
        if (!enabled()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        var result = new ArrayList<CalendarEntry>();
        var url =
                URL
                        + "?singleEvents=true&maxResults=2500&timeMin="
                        + config.start()
                        + "T00:00:00%2B07:00&timeMax="
                        + config.end().plusDays(1)
                        + "T00:00:00%2B07:00";
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            String next = "";
            do {
                var request =
                        HttpRequest.newBuilder(URI.create(url + next))
                                .timeout(Duration.ofSeconds(10))
                                .header("X-Goog-Api-Key", key)
                                .build();
                var response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) throw new IOException();
                var page = json.readTree(response.body());
                result.addAll(parse(page));
                String token = page.path("nextPageToken").asString("");
                next =
                        token.isBlank()
                                ? ""
                                : "&pageToken=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
            } while (!next.isEmpty());
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        } catch (IOException | RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
        }
    }
}
