package ru.hackathon.qaservice.api;

import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpResponseException;
import io.javalin.http.staticfiles.Location;
import io.javalin.json.JavalinJackson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.hackathon.qaservice.Json;
import ru.hackathon.qaservice.api.dto.ErrorResponse;
import ru.hackathon.qaservice.qa.ConflictException;
import ru.hackathon.qaservice.qa.NotFoundException;
import ru.hackathon.qaservice.qa.QaService;
import ru.hackathon.qaservice.qa.ValidationException;

import java.util.Map;

/**
 * Настройка HTTP-сервера: маршруты REST API, обработка ошибок и статика веб-интерфейса.
 */
public final class ApiServer {

    private static final Logger log = LoggerFactory.getLogger(ApiServer.class);
    private static final String ERROR_HANDLED = "qa-error-handled";

    private ApiServer() {
    }

    public static Javalin create(QaService qaService) {
        RunController runs = new RunController(qaService, Json.mapper());
        ProjectController projects = new ProjectController(qaService);

        Javalin app = Javalin.create(config -> {
            config.jsonMapper(new JavalinJackson(Json.prettyMapper(), false));
            // простой веб-интерфейс (доп. задание) лежит в resources/public
            config.staticFiles.add("/public", Location.CLASSPATH);
        });

        app.get("/api/health", ctx -> ctx.json(Map.of("status", "UP")));

        // справочники
        app.get("/api/projects", projects::listProjects);
        app.get("/api/projects/{projectId}/scenarios", projects::listScenarios);
        app.get("/api/profiles", projects::listProfiles);

        // запуски
        app.post("/api/runs", runs::create);
        app.get("/api/runs/{qaRunId}", runs::get);
        app.post("/api/runs/{qaRunId}/execute", runs::execute);
        app.post("/api/runs/{qaRunId}/repeat", runs::repeat);
        app.get("/api/runs/{qaRunId}/journal", runs::journal);

        // история и сводка
        app.get("/api/projects/{projectId}/runs", projects::history);
        app.get("/api/projects/{projectId}/summary", projects::summary);

        // ошибки - всегда в формате {"code": ..., "message": ...}
        app.exception(NotFoundException.class, (e, ctx) -> error(ctx, 404, e.code(), e.getMessage()));
        app.exception(ConflictException.class, (e, ctx) -> error(ctx, 409, e.code(), e.getMessage()));
        app.exception(ValidationException.class, (e, ctx) -> error(ctx, 400, e.code(), e.getMessage()));
        app.exception(BadRequestException.class, (e, ctx) -> error(ctx, 400, e.code(), e.getMessage()));
        app.exception(HttpResponseException.class, (e, ctx) -> {
            // так Javalin сообщает, например, о несуществующем маршруте
            if (e.getStatus() == 404) {
                error(ctx, 404, "NOT_FOUND", routeNotFound(ctx));
            } else {
                error(ctx, e.getStatus(), "HTTP_" + e.getStatus(), e.getMessage());
            }
        });
        app.exception(Exception.class, (e, ctx) -> {
            log.error("Unhandled error on {} {}", ctx.method(), ctx.path(), e);
            error(ctx, 500, "INTERNAL_ERROR", "Внутренняя ошибка сервиса, подробности в логе приложения");
        });
        app.error(404, ctx -> {
            if (ctx.attribute(ERROR_HANDLED) == null) {
                error(ctx, 404, "NOT_FOUND", routeNotFound(ctx));
            }
        });

        // без charset Windows PowerShell 5.1 читает ответ как Latin-1 и ломает кириллицу
        app.after(ctx -> {
            String type = ctx.res().getContentType();
            if (type != null && type.startsWith("application/json") && !type.contains("charset")) {
                ctx.contentType("application/json; charset=utf-8");
            }
        });
        return app;
    }

    private static String routeNotFound(Context ctx) {
        return "Маршрут " + ctx.method() + " " + ctx.path() + " не найден";
    }

    private static void error(Context ctx, int status, String code, String message) {
        ctx.attribute(ERROR_HANDLED, true);
        ctx.status(status);
        ctx.json(new ErrorResponse(code, message));
    }
}
