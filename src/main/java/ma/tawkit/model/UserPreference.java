package ma.tawkit.model;


public class UserPreference {

    private int userId;
    private String language;
    private String theme;
    private int timeFormat;
    private boolean notifications;
    private String quoteMode;
    private int quoteDurationSec;
    private Integer reciterId;
    private String playMode;
    private int volume;
    private int fontSize;
    private int hijriOffset;
    private Integer lastSurah;
    private Integer lastAyah;

    public UserPreference() {
    }

    // Getters et Setters

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getTheme() { return theme; }
    public void setTheme(String theme) { this.theme = theme; }

    public int getTimeFormat() { return timeFormat; }
    public void setTimeFormat(int timeFormat) { this.timeFormat = timeFormat; }

    public boolean isNotifications() { return notifications; }
    public void setNotifications(boolean notifications) { this.notifications = notifications; }

    public String getQuoteMode() { return quoteMode; }
    public void setQuoteMode(String quoteMode) { this.quoteMode = quoteMode; }

    public int getQuoteDurationSec() { return quoteDurationSec; }
    public void setQuoteDurationSec(int quoteDurationSec) { this.quoteDurationSec = quoteDurationSec; }

    public Integer getReciterId() { return reciterId; }
    public void setReciterId(Integer reciterId) { this.reciterId = reciterId; }

    public String getPlayMode() { return playMode; }
    public void setPlayMode(String playMode) { this.playMode = playMode; }

    public int getVolume() { return volume; }
    public void setVolume(int volume) { this.volume = volume; }

    public int getFontSize() { return fontSize; }
    public void setFontSize(int fontSize) { this.fontSize = fontSize; }

    public int getHijriOffset() { return hijriOffset; }
    public void setHijriOffset(int hijriOffset) { this.hijriOffset = hijriOffset; }

    public Integer getLastSurah() { return lastSurah; }
    public void setLastSurah(Integer lastSurah) { this.lastSurah = lastSurah; }

    public Integer getLastAyah() { return lastAyah; }
    public void setLastAyah(Integer lastAyah) { this.lastAyah = lastAyah; }

    @Override
    public String toString() {
        return "UserPreference{" +
                "userId=" + userId +
                ", language='" + language + '\'' +
                ", theme='" + theme + '\'' +
                ", timeFormat=" + timeFormat +
                ", notifications=" + notifications +
                ", volume=" + volume +
                ", fontSize=" + fontSize +
                '}';
    }
}
