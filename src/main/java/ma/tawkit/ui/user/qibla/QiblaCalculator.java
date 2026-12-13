package ma.tawkit.ui.user.qibla;

public final class QiblaCalculator {

    private static final double KAABA_LAT = 21.4225;
    private static final double KAABA_LON = 39.8262;

    private QiblaCalculator() {}

    /** Angle en degrés (0 = nord, 90 = est) entre la ville et La Mecque. */
    public static double bearing(double lat, double lon) {
        double phi = Math.toRadians(lat);
        double phiK = Math.toRadians(KAABA_LAT);
        double dLambda = Math.toRadians(KAABA_LON - lon);

        double y = Math.sin(dLambda);
        double x = Math.cos(phi) * Math.tan(phiK)
                 - Math.sin(phi) * Math.cos(dLambda);

        double deg = Math.toDegrees(Math.atan2(y, x));
        return (deg + 360.0) % 360.0;
    }
}
