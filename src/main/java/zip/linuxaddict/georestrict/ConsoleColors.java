package zip.linuxaddict.georestrict;

public final class ConsoleColors {

    private static final String ESC = "\u001B[";
    public static final String RESET = ESC + "0m";
    public static final String BOLD = ESC + "1m";

    private ConsoleColors() {}

    public static String color256(int code, String text) {
        return ESC + "38;5;" + code + "m" + text + RESET;
    }

    public static String boldColor256(int code, String text) {
        return ESC + "1;38;5;" + code + "m" + text + RESET;
    }

    public static String bold(String text) {
        return BOLD + text + RESET;
    }

    public static String strip(String text) {
        return text == null ? "" : text.replaceAll("\u001B\\[[0-9;]*m", "");
    }
}
