import java.sql.DriverManager;

/** Bootstrap only the private PostgreSQL cluster created by gitimpact.ps1. */
public class SetupDatabase {
    public static void main(String[] args) throws Exception {
        String password = System.getenv("DB_PASSWORD");
        if (password == null || !password.matches("[0-9A-F]{64}")) {
            throw new IllegalArgumentException("Missing local application password");
        }
        try (var connection = DriverManager.getConnection("jdbc:postgresql://127.0.0.1:55432/postgres",
                "gitimpact_admin", System.getenv("GITIMPACT_BOOTSTRAP_PASSWORD"));
             var sql = connection.createStatement()) {
            // Only the bootstrap process gets the cluster owner credential.
            try (var roles = sql.executeQuery("select 1 from pg_roles where rolname = 'gitimpact'")) {
                if (!roles.next()) {
                    sql.execute("create role gitimpact login nosuperuser nocreatedb nocreaterole password '" + password + "'");
                }
            }
            try (var db = sql.executeQuery("select 1 from pg_database where datname = 'gitimpact'")) {
                if (!db.next()) sql.execute("create database gitimpact owner gitimpact");
            }
        }
    }
}
