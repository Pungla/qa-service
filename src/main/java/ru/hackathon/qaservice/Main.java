package ru.hackathon.qaservice;

/**
 * Точка входа: читает настройки и запускает QA-сервис.
 */
public class Main {

    public static void main(String[] args) {
        AppConfig config = AppConfig.load();
        try {
            QaApplication app = QaApplication.start(config);
            Runtime.getRuntime().addShutdownHook(new Thread(app::close, "qa-shutdown"));
        } catch (RuntimeException e) {
            System.err.println("Не удалось запустить QA-сервис: " + e.getMessage());
            System.err.println("Проверьте, что PostgreSQL запущен, а параметры db.url, db.user, db.password "
                    + "и server.port заданы верно (см. README).");
            System.exit(1);
        }
    }
}
