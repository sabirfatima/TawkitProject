package ma.tawkit.model;

public class Ayah {

    private int id;
    private int surahId;
    private int number;
    private String textAr;

    public Ayah() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getSurahId() {
        return surahId;
    }

    public void setSurahId(int surahId) {
        this.surahId = surahId;
    }

    public int getNumber() {
        return number;
    }

    public void setNumber(int number) {
        this.number = number;
    }

    public String getTextAr() {
        return textAr;
    }

    public void setTextAr(String textAr) {
        this.textAr = textAr;
    }

    @Override
    public String toString() {
        return "Ayah{" + "id=" + id + ", surahId=" + surahId + ", number=" + number + ", textAr='" + textAr + "'" + "}";
    }
}
