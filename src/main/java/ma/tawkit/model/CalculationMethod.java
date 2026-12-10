package ma.tawkit.model;


public class CalculationMethod {

    private int id;
    private String name;
    private String adhanCode;
    private double fajrAngle;
    private double ishaAngle;

    public CalculationMethod() {
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAdhanCode() { return adhanCode; }
    public void setAdhanCode(String adhanCode) {
        this.adhanCode = adhanCode;
    }

    public double getFajrAngle() { return fajrAngle; }
    public void setFajrAngle(double fajrAngle) {
        this.fajrAngle = fajrAngle;
    }

    public double getIshaAngle() { return ishaAngle; }
    public void setIshaAngle(double ishaAngle) {
        this.ishaAngle = ishaAngle;
    }

    @Override
    public String toString() {
        return "CalculationMethod{id=" + id +
                ", name='" + name +
                "', adhanCode='" + adhanCode +
                "', fajrAngle=" + fajrAngle +
                ", ishaAngle=" + ishaAngle + "}";
    }
}
