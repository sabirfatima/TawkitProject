
import java.sql.SQLException;

public class Main {

    public static void main(String[] args) throws SQLException {

        HolidayDao dao = new HolidayDao();

        // 1. TEST findAll()
        System.out.println("===== FIND ALL =====");

        for (Holiday h : dao.findAll()) {
            System.out.println(h);
        }

        // 2. TEST findById()
        System.out.println("\n===== FIND BY ID =====");

        Holiday existing = dao.findById(1);
        System.out.println(existing);

        // 3. TEST insert()
        System.out.println("\n===== INSERT =====");

        Holiday h = new Holiday();
        h.setType("NATIONAL");
        h.setCountryId(1);
        h.setGregMonth(11);
        h.setGregDay(18);
        h.setNameFr("Test Fete CRUD 2026");
        h.setNameAr("عيد تجريبي");
        h.setNameEn("Test Holiday");

        dao.insert(h);

        // Récupérer la fête ajoutée
        Holiday inserted = dao.findAll().stream()
                .filter(x -> "Test Fete CRUD 2026".equals(x.getNameFr()))
                .findFirst()
                .orElse(null);

        if (inserted != null) {

            int id = inserted.getId();
            System.out.println("Ajout réussi ! ID = " + id);

            // 4. TEST update()
            System.out.println("\n===== UPDATE =====");

            inserted.setNameFr("Test Fete CRUD Modifie");
            dao.update(inserted);

            System.out.println(dao.findById(id));

            // 5. TEST delete()
            System.out.println("\n===== DELETE =====");

            dao.delete(id);

            System.out.println("Suppression réussie !");
            System.out.println("Après suppression : "
                    + dao.findById(id));
        }

        DatabaseManager.closePool();
    }
}
