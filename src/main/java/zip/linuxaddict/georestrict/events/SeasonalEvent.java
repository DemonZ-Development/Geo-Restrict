package zip.linuxaddict.georestrict.events;

public enum SeasonalEvent {
    NEW_YEAR("New Year's Day", "Happy New Year!",
        "Demonz Development wishes you and your players a Happy New Year!",
        220),
    VALENTINES("Valentine's Day", "Happy Valentine's Day!",
        "Demonz Development wishes you and your players a lovely Valentine's Day!",
        211),
    EASTER("Easter Sunday", "Happy Easter!",
        "Demonz Development wishes you and your players a Happy Easter!",
        141),
    ST_PATRICKS("St. Patrick's Day", "Happy St. Patrick's Day!",
        "Demonz Development wishes you and your players a lucky St. Patrick's Day!",
        82),
    HALLOWEEN("Halloween", "Happy Halloween!",
        "Demonz Development wishes you and your players a spooky Halloween!",
        208),
    CHRISTMAS("Christmas Day", "Merry Christmas!",
        "Demonz Development wishes you and your players a Merry Christmas!",
        196);

    private final String displayName;
    private final String shortWish;
    private final String consoleWish;
    private final int color256;

    SeasonalEvent(String displayName, String shortWish, String consoleWish, int color256) {
        this.displayName = displayName;
        this.shortWish = shortWish;
        this.consoleWish = consoleWish;
        this.color256 = color256;
    }

    public String displayName() {
        return displayName;
    }

    public String shortWish() {
        return shortWish;
    }

    public String consoleWish() {
        return consoleWish;
    }

    public int color256() {
        return color256;
    }
}
