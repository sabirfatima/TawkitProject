
package ma.tawkit.i18n;

public class I18nTest {

    public static void main(String[] args) {

        System.out.println("=== FRENCH ===");
        System.out.println("RTL: " + I18n.isRightToLeft());
        System.out.println(I18n.get("login.title"));
        System.out.println(I18n.get("admin", "admin.dashboard"));
        System.out.println(I18n.get("user", "user.prayerTimes"));

        System.out.println("\n=== ENGLISH ===");
        I18n.setLanguage("en");
        System.out.println("RTL: " + I18n.isRightToLeft());
        System.out.println(I18n.get("login.title"));
        System.out.println(I18n.get("admin", "admin.dashboard"));
        System.out.println(I18n.get("user", "user.prayerTimes"));

        System.out.println("\n=== ARABIC ===");
        I18n.setLanguage("ar");
        System.out.println("RTL: " + I18n.isRightToLeft());
        System.out.println(I18n.get("login.title"));
        System.out.println(I18n.get("admin", "admin.dashboard"));
        System.out.println(I18n.get("user", "user.prayerTimes"));

        System.out.println("\n=== BACK TO FRENCH ===");
        I18n.setLanguage("fr");
        System.out.println("RTL: " + I18n.isRightToLeft());
        System.out.println(I18n.get("login.title"));
        System.out.println(I18n.get("admin", "admin.dashboard"));
        System.out.println(I18n.get("user", "user.prayerTimes"));
    }
}
