package ma.tawkit.dao;

import ma.tawkit.model.*;
import ma.tawkit.config.*;
import ma.tawkit.database.*;


import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class UserPreferenceDao extends BaseDao {

    // 1. Récupérer toutes les préférences
    public List<UserPreference> findAll() throws SQLException {
        List<UserPreference> preferences = new ArrayList<>();

        String sql = "SELECT * FROM user_preference";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                preferences.add(mapResultSet(rs));
            }
        }

        return preferences;
    }

    // 2. Récupérer les préférences d'un utilisateur
    public UserPreference findById(int userId) throws SQLException {
        String sql = "SELECT * FROM user_preference WHERE user_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }

        return null;
    }

    // 3. Ajouter des préférences
    public void insert(UserPreference p) throws SQLException {
        String sql = """
            INSERT INTO user_preference
            (user_id, language, theme, time_format, notifications,
             quote_mode, quote_duration_sec, reciter_id, play_mode,
             volume, font_size, hijri_offset, last_surah, last_ayah)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            setParameters(ps, p);
            ps.executeUpdate();
        }
    }

    // 4. Modifier des préférences
    public void update(UserPreference p) throws SQLException {
        String sql = """
            UPDATE user_preference SET
            language = ?, theme = ?, time_format = ?, notifications = ?,
            quote_mode = ?, quote_duration_sec = ?, reciter_id = ?,
            play_mode = ?, volume = ?, font_size = ?, hijri_offset = ?,
            last_surah = ?, last_ayah = ?
            WHERE user_id = ?
            """;

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, p.getLanguage());
            ps.setString(2, p.getTheme());
            ps.setInt(3, p.getTimeFormat());
            ps.setBoolean(4, p.isNotifications());
            ps.setString(5, p.getQuoteMode());
            ps.setInt(6, p.getQuoteDurationSec());

            setNullableInt(ps, 7, p.getReciterId());

            ps.setString(8, p.getPlayMode());
            ps.setInt(9, p.getVolume());
            ps.setInt(10, p.getFontSize());
            ps.setInt(11, p.getHijriOffset());

            setNullableInt(ps, 12, p.getLastSurah());
            setNullableInt(ps, 13, p.getLastAyah());

            ps.setInt(14, p.getUserId());

            ps.executeUpdate();
        }
    }

    // 5. Supprimer les préférences
    public void delete(int userId) throws SQLException {
        String sql = "DELETE FROM user_preference WHERE user_id = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.executeUpdate();
        }
    }

    // Convertir une ligne SQL en objet Java
    private UserPreference mapResultSet(ResultSet rs) throws SQLException {
        UserPreference p = new UserPreference();

        p.setUserId(rs.getInt("user_id"));
        p.setLanguage(rs.getString("language"));
        p.setTheme(rs.getString("theme"));
        p.setTimeFormat(rs.getInt("time_format"));
        p.setNotifications(rs.getBoolean("notifications"));
        p.setQuoteMode(rs.getString("quote_mode"));
        p.setQuoteDurationSec(rs.getInt("quote_duration_sec"));

        int reciterId = rs.getInt("reciter_id");
        p.setReciterId(rs.wasNull() ? null : reciterId);

        p.setPlayMode(rs.getString("play_mode"));
        p.setVolume(rs.getInt("volume"));
        p.setFontSize(rs.getInt("font_size"));
        p.setHijriOffset(rs.getInt("hijri_offset"));

        int lastSurah = rs.getInt("last_surah");
        p.setLastSurah(rs.wasNull() ? null : lastSurah);

        int lastAyah = rs.getInt("last_ayah");
        p.setLastAyah(rs.wasNull() ? null : lastAyah);

        return p;
    }

    // Préparer les paramètres pour INSERT
    private void setParameters(PreparedStatement ps, UserPreference p)
            throws SQLException {

        ps.setInt(1, p.getUserId());
        ps.setString(2, p.getLanguage());
        ps.setString(3, p.getTheme());
        ps.setInt(4, p.getTimeFormat());
        ps.setBoolean(5, p.isNotifications());
        ps.setString(6, p.getQuoteMode());
        ps.setInt(7, p.getQuoteDurationSec());

        setNullableInt(ps, 8, p.getReciterId());

        ps.setString(9, p.getPlayMode());
        ps.setInt(10, p.getVolume());
        ps.setInt(11, p.getFontSize());
        ps.setInt(12, p.getHijriOffset());

        setNullableInt(ps, 13, p.getLastSurah());
        setNullableInt(ps, 14, p.getLastAyah());
    }

    // Gérer les valeurs entières nulles
    private void setNullableInt(PreparedStatement ps, int index, Integer value)
            throws SQLException {

        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }
}
