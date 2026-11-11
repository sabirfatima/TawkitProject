package ma.tawkit.model;


public class Reciter {

    private int id;
    private String name;
    private String audioBaseUrl;
    private boolean active;

    public Reciter() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAudioBaseUrl() {
        return audioBaseUrl;
    }

    public void setAudioBaseUrl(String audioBaseUrl) {
        this.audioBaseUrl = audioBaseUrl;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return "Reciter{id=" + id +
                ", name='" + name +
                "', audioBaseUrl='" + audioBaseUrl +
                "', active=" + active + "}";
    }
}
