package ma.tawkit.model;


public class City {

    private int id;
    private int countryId;
    private int methodId;
    private String nameFr;
    private String nameAr;
    private String nameEn;
    private double latitude;
    private double longitude;
    private String timezone;

    public City() {
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getCountryId() { return countryId; }
    public void setCountryId(int countryId) { this.countryId = countryId; }

    public int getMethodId() { return methodId; }
    public void setMethodId(int methodId) { this.methodId = methodId; }

    public String getNameFr() { return nameFr; }
    public void setNameFr(String nameFr) { this.nameFr = nameFr; }

    public String getNameAr() { return nameAr; }
    public void setNameAr(String nameAr) { this.nameAr = nameAr; }

    public String getNameEn() { return nameEn; }
    public void setNameEn(String nameEn) { this.nameEn = nameEn; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }

    @Override
    public String toString() {
        return "City{id=" + id +
                ", nameFr='" + nameFr +
                "', latitude=" + latitude +
                ", longitude=" + longitude +
                ", timezone='" + timezone + "'}";
    }
}
