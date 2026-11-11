package ma.tawkit.model;


public class Holiday {

    private int id;
    private String type;
    private Integer countryId;
    private Integer hijriMonth;
    private Integer hijriDay;
    private Integer gregMonth;
    private Integer gregDay;
    private String nameFr;
    private String nameAr;
    private String nameEn;

    public Holiday() {
    }

    // Getters et Setters

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Integer getCountryId() {
        return countryId;
    }

    public void setCountryId(Integer countryId) {
        this.countryId = countryId;
    }

    public Integer getHijriMonth() {
        return hijriMonth;
    }

    public void setHijriMonth(Integer hijriMonth) {
        this.hijriMonth = hijriMonth;
    }

    public Integer getHijriDay() {
        return hijriDay;
    }

    public void setHijriDay(Integer hijriDay) {
        this.hijriDay = hijriDay;
    }

    public Integer getGregMonth() {
        return gregMonth;
    }

    public void setGregMonth(Integer gregMonth) {
        this.gregMonth = gregMonth;
    }

    public Integer getGregDay() {
        return gregDay;
    }

    public void setGregDay(Integer gregDay) {
        this.gregDay = gregDay;
    }

    public String getNameFr() {
        return nameFr;
    }

    public void setNameFr(String nameFr) {
        this.nameFr = nameFr;
    }

    public String getNameAr() {
        return nameAr;
    }

    public void setNameAr(String nameAr) {
        this.nameAr = nameAr;
    }

    public String getNameEn() {
        return nameEn;
    }

    public void setNameEn(String nameEn) {
        this.nameEn = nameEn;
    }

    @Override
    public String toString() {
        return "Holiday{" +
                "id=" + id +
                ", type='" + type + '\'' +
                ", nameFr='" + nameFr + '\'' +
                ", nameAr='" + nameAr + '\'' +
                ", nameEn='" + nameEn + '\'' +
                '}';
    }
}

