package ma.tawkit.ui.user;

import ma.tawkit.dao.CityDao;
import ma.tawkit.dao.CountryDao;
import ma.tawkit.i18n.I18n;
import ma.tawkit.model.City;
import ma.tawkit.model.Country;

import javax.swing.*;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Function;

/**
 * Listes déroulantes toujours à jour : la base est relue chaque fois que l'utilisateur ouvre la liste,
 * donc un ajout du Super Admin apparaît sans redémarrer ni se reconnecter.
 */
public final class LiveLists {

    private static final Map<Integer, Country> COUNTRIES = new HashMap<>();

    private LiveLists() {}

    public static <T> void refreshOnOpen(JComboBox<T> combo, Callable<List<T>> loader, Function<T, Integer> idOf) {
        combo.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent event) {
                List<T> items;
                try {
                    items = loader.call();
                } catch (Exception e) {
                    System.err.println("Actualisation de la liste : " + e.getMessage());
                    return;   // base injoignable : on garde la liste actuelle
                }

                @SuppressWarnings("unchecked")
                T current = (T) combo.getSelectedItem();
                Integer currentId = current == null ? null : idOf.apply(current);

                // Recharger la liste ne doit pas compter comme un choix de l'utilisateur
                ActionListener[] listeners = combo.getActionListeners();
                for (ActionListener l : listeners) combo.removeActionListener(l);

                combo.removeAllItems();
                T again = null;
                for (T item : items) {
                    combo.addItem(item);
                    if (currentId != null && currentId.equals(idOf.apply(item))) again = item;
                }
                combo.setSelectedItem(again);

                for (ActionListener l : listeners) combo.addActionListener(l);
            }

            @Override public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {}
            @Override public void popupMenuCanceled(PopupMenuEvent event) {}
        });
    }

    /** Toutes les villes, classées par pays puis par nom. */
    public static List<City> cities() throws SQLException {
        loadCountries();
        Collator order = Collator.getInstance(Locale.forLanguageTag(I18n.getCurrentLanguage()));
        List<City> list = new ArrayList<>(new CityDao().findAll());
        list.sort((a, b) -> {
            int byCountry = order.compare(countryName(a.getCountryId()), countryName(b.getCountryId()));
            return byCountry != 0 ? byCountry : order.compare(cityName(a), cityName(b));
        });
        return list;
    }

    /** « Ville — Pays » dans la langue de l'application. */
    public static String label(City city) {
        if (!COUNTRIES.containsKey(city.getCountryId())) {
            try {
                loadCountries();
            } catch (SQLException e) {
                System.err.println("Pays : " + e.getMessage());
            }
        }
        String country = countryName(city.getCountryId());
        return country.isEmpty() ? cityName(city) : cityName(city) + " — " + country;
    }

    private static void loadCountries() throws SQLException {
        for (Country c : new CountryDao().findAll()) COUNTRIES.put(c.getId(), c);
    }

    private static String cityName(City c) {
        return pick(c.getNameFr(), c.getNameAr(), c.getNameEn());
    }

    private static String countryName(int id) {
        Country c = COUNTRIES.get(id);
        return c == null ? "" : pick(c.getNameFr(), c.getNameAr(), c.getNameEn());
    }

    private static String pick(String fr, String ar, String en) {
        String chosen = switch (I18n.getCurrentLanguage()) {
            case "ar" -> ar;
            case "en" -> en;
            default -> fr;
        };
        if (chosen == null || chosen.isBlank()) chosen = fr;
        return chosen == null ? "" : chosen;
    }
}
