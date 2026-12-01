
package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    private static final String URL =
            "jdbc:mysql://localhost:3306/urban_wildlife_rescue";

    private static final String USER = "root";

    private static final String PASSWORD = "Ruvee";

    public static Connection getConnection() throws SQLException {

        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public static void testConnection() {

        try (Connection connection = getConnection()) {

            if (connection != null) {
                System.out.println("Database connected successfully!");
            }

        } catch (SQLException e) {

            System.out.println("Database connection failed!");
            System.out.println(e.getMessage());
        }
    }
}
