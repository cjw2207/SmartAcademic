package server;

import database.DatabaseManager;

import java.nio.file.Path;
import java.util.Properties;
import java.nio.file.Files;

/** Entry point for the separate login authentication server. */
public final class ServerMain {
    private ServerMain() {}

    public static void main(String[] args) {
        try {
            Properties properties = new Properties();
            Path config = Path.of("config", "auth.properties");
            if (Files.exists(config)) {
                try (var input = Files.newInputStream(config)) { properties.load(input); }
            }
            int port = Integer.parseInt(properties.getProperty("auth.server.port", "55555").trim());
            DatabaseManager database = new DatabaseManager(Path.of("config", "db.properties"));
            LoginServer server = new LoginServer(database, port);
            Runtime.getRuntime().addShutdownHook(new Thread(server::close));
            server.start();
        } catch (Exception ex) {
            System.err.println("로그인 서버 실행 실패: " + ex.getMessage());
            System.exit(1);
        }
    }
}
