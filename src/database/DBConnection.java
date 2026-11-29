package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    private static final String URL =
            "jdbc:mysql://localhost:3306/urban_wildlife_rescue";

    private static final String USER = "root";

    // Enter your MySQL password locally
    private static final String PASSWORD = "Ruvee";

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}