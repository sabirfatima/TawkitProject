package ma.tawkit.utils;

import ma.tawkit.model.City;

public final class CityUtils {

    private CityUtils() {}

    public static City getDefaultCity() {
        City c = new City();
        c.setId(1);
        c.setNameFr("Casablanca");
        c.setNameAr("الدار البيضاء");
        c.setNameEn("Casablanca");
        c.setLatitude(33.5731);
        c.setLongitude(-7.5898);
        c.setTimezone("Africa/Casablanca");
        return c;
    }
}