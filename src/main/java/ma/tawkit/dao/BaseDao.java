package ma.tawkit.dao;

import ma.tawkit.model.*;
import ma.tawkit.config.*;
import ma.tawkit.database.*;


import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class BaseDao {

    // Obtenir une connexion
    protected Connection getConnection() throws SQLException {
        return DatabaseManager.getConnection();
    }

    // Exécuter un SELECT
    protected ResultSet executeQuery(
            PreparedStatement statement) throws SQLException {
        return statement.executeQuery();
    }

    // Exécuter INSERT, UPDATE ou DELETE
    protected int executeUpdate(
            PreparedStatement statement) throws SQLException {
        return statement.executeUpdate();
    }
}
