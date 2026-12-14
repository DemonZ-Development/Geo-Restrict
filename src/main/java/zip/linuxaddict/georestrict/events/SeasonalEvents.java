package zip.linuxaddict.georestrict.events;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class SeasonalEvents {

    public static final class Occurrence {
        public final SeasonalEvent event;
        public final LocalDate date;
        public final long daysUntil;

        public Occurrence(SeasonalEvent event, LocalDate date, long daysUntil) {
            this.event = event;
            this.date = date;
            this.daysUntil = daysUntil;
        }
    }

    private SeasonalEvents() {}

    public static LocalDate dateInYear(SeasonalEvent event, int year) {
        return switch (event) {
            case NEW_YEAR -> LocalDate.of(year, 1, 1);
            case VALENTINES -> LocalDate.of(year, 2, 14);
            case EASTER -> easterSunday(year);
            case ST_PATRICKS -> LocalDate.of(year, 3, 17);
            case HALLOWEEN -> LocalDate.of(year, 10, 31);
            case CHRISTMAS -> LocalDate.of(year, 12, 25);
        };
    }

    public static LocalDate easterSunday(int year) {
        int a = year % 19;
        int b = year % 4;
        int c = year % 7;
        int d = (19 * a + 24) % 30;
        int e = (2 * b + 4 * c + 6 * d + 5) % 7;
        int dayOfYear = 22 + d + e;
        if (d == 29 && e == 6) {
            dayOfYear = 50;
        } else if (d == 28 && e == 6 && a > 10) {
            dayOfYear = 49;
        }
        if (dayOfYear > 31) {
            return LocalDate.of(year, 4, dayOfYear - 31);
        }
        return LocalDate.of(year, 3, dayOfYear);
    }

    public static Optional<SeasonalEvent> activeOn(LocalDate today) {
        if (today == null) return Optional.empty();
        for (SeasonalEvent event : SeasonalEvent.values()) {
            if (dateInYear(event, today.getYear()).equals(today)) {
                return Optional.of(event);
            }
        }
        return Optional.empty();
    }

    public static Occurrence nextOccurrence(SeasonalEvent event, LocalDate today) {
        LocalDate thisYear = dateInYear(event, today.getYear());
        LocalDate date = thisYear.isBefore(today) ? dateInYear(event, today.getYear() + 1) : thisYear;
        return new Occurrence(event, date, ChronoUnit.DAYS.between(today, date));
    }

    public static List<Occurrence> upcoming(LocalDate today, int withinDays) {
        List<Occurrence> out = new ArrayList<>();
        if (today == null || withinDays <= 0) return out;
        for (SeasonalEvent event : SeasonalEvent.values()) {
            Occurrence next = nextOccurrence(event, today);
            if (next.daysUntil >= 1 && next.daysUntil <= withinDays) {
                out.add(next);
            }
        }
        out.sort(Comparator.comparingLong(o -> o.daysUntil));
        return out;
    }
}
