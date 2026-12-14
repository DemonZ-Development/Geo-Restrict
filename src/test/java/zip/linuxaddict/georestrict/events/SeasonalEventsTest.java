package zip.linuxaddict.georestrict.events;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonalEventsTest {

    @Test
    void christmasIsActiveOnDecember25() {
        assertEquals(SeasonalEvent.CHRISTMAS,
            SeasonalEvents.activeOn(LocalDate.of(2026, 12, 25)).orElseThrow());
    }

    @Test
    void christmasCountdownStartsOneMonthAhead() {
        List<SeasonalEvents.Occurrence> upcoming =
            SeasonalEvents.upcoming(LocalDate.of(2026, 11, 25), 30);
        assertTrue(upcoming.stream().anyMatch(o ->
            o.event == SeasonalEvent.CHRISTMAS && o.daysUntil == 30), upcoming.toString());
        assertTrue(SeasonalEvents.upcoming(LocalDate.of(2026, 11, 24), 30).stream()
            .noneMatch(o -> o.event == SeasonalEvent.CHRISTMAS));
    }

    @Test
    void halloweenAndNewYearAreDetectedAcrossYearBoundary() {
        assertEquals(SeasonalEvent.HALLOWEEN,
            SeasonalEvents.activeOn(LocalDate.of(2026, 10, 31)).orElseThrow());
        SeasonalEvents.Occurrence newYear =
            SeasonalEvents.nextOccurrence(SeasonalEvent.NEW_YEAR, LocalDate.of(2026, 12, 25));
        assertEquals(LocalDate.of(2027, 1, 1), newYear.date);
        assertEquals(7, newYear.daysUntil);
    }

    @Test
    void easterSundayMatchesKnownDates() {
        assertEquals(LocalDate.of(2000, 4, 23), SeasonalEvents.easterSunday(2000));
        assertEquals(LocalDate.of(2018, 4, 1), SeasonalEvents.easterSunday(2018));
        assertEquals(LocalDate.of(2024, 3, 31), SeasonalEvents.easterSunday(2024));
        assertEquals(LocalDate.of(2025, 4, 20), SeasonalEvents.easterSunday(2025));
        assertEquals(LocalDate.of(2026, 4, 5), SeasonalEvents.easterSunday(2026));
        assertEquals(LocalDate.of(2027, 3, 28), SeasonalEvents.easterSunday(2027));
        assertEquals(LocalDate.of(1981, 4, 19), SeasonalEvents.easterSunday(1981));
    }

    @Test
    void upcomingIsSortedSoonestFirst() {
        List<SeasonalEvents.Occurrence> upcoming =
            SeasonalEvents.upcoming(LocalDate.of(2026, 12, 20), 30);
        assertEquals(SeasonalEvent.CHRISTMAS, upcoming.get(0).event);
        assertEquals(5, upcoming.get(0).daysUntil);
        assertEquals(12, upcoming.get(1).daysUntil);
        assertEquals(SeasonalEvent.NEW_YEAR, upcoming.get(1).event);
    }
}
