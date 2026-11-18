package ma.tawkit.model;

public class Surah {

    private int id;
    private String nameAr;
    private String nameFr;
    private String nameEn;
    private int ayahCount;
    private String revelationType;

    public Surah() {
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNameAr() {
        return nameAr;
    }

    public void setNameAr(String nameAr) {
        this.nameAr = nameAr;
    }

    public String getNameFr() {
        return nameFr;
    }

    public void setNameFr(String nameFr) {
        this.nameFr = nameFr;
    }

    public String getNameEn() {
        return nameEn;
    }

    public void setNameEn(String nameEn) {
        this.nameEn = nameEn;
    }

    public int getAyahCount() {
        return ayahCount;
    }

    public void setAyahCount(int ayahCount) {
        this.ayahCount = ayahCount;
    }

    public String getRevelationType() {
        return revelationType;
    }

    public void setRevelationType(String revelationType) {
        this.revelationType = revelationType;
    }

    @Override
    public String toString() {
        return "Surah{" + "id=" + id + ", nameAr='" + nameAr + "'" + ", nameFr='" + nameFr + "'" + ", nameEn='" + nameEn + "'" + ", ayahCount=" + ayahCount + ", revelationType='" + revelationType + "'" + "}";
    }
}
