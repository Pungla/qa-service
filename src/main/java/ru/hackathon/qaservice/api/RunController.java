package ru.hackathon.qaservice.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import io.javalin.http.Context;
import ru.hackathon.qaservice.api.dto.CreateRunRequest;
import ru.hackathon.qaservice.api.dto.JournalResponse;
import ru.hackathon.qaservice.api.dto.RunResponse;
import ru.hackathon.qaservice.qa.CreateRunCommand;
import ru.hackathon.qaservice.qa.QaService;
import ru.hackathon.qaservice.qa.model.RunDetails;

import java.util.List;

/**
 * Запуски: создание, выполнение, повтор, результат и журнал.
 */
public class RunController {

    private final QaService qaService;
    private final ObjectMapper mapper;

    public RunController(QaService qaService, ObjectMapper mapper) {
        this.qaService = qaService;
        this.mapper = mapper;
    }

    /** POST /api/runs */
    public void create(Context ctx) {
        CreateRunRequest body = readBody(ctx, CreateRunRequest.class);
        RunDetails run = qaService.createRun(new CreateRunCommand(body.projectId(), body.scenarioId(),
                body.profileId(), body.expectedStatus(), body.expectedAmount()));
        ctx.status(201);
        ctx.header("Location", "/api/runs/" + run.run().id());
        ctx.json(RunResponse.from(run));
    }

    /** GET /api/runs/{qaRunId} */
    public void get(Context ctx) {
        ctx.json(RunResponse.from(qaService.getRun(ctx.pathParam("qaRunId"))));
    }

    /** POST /api/runs/{qaRunId}/execute */
    public void execute(Context ctx) {
        ctx.json(RunResponse.from(qaService.executeRun(ctx.pathParam("qaRunId"))));
    }

    /** POST /api/runs/{qaRunId}/repeat */
    public void repeat(Context ctx) {
        RunDetails run = qaService.repeatRun(ctx.pathParam("qaRunId"));
        ctx.status(201);
        ctx.header("Location", "/api/runs/" + run.run().id());
        ctx.json(RunResponse.from(run));
    }

    /** GET /api/runs/{qaRunId}/journal */
    public void journal(Context ctx) {
        ctx.json(JournalResponse.from(qaService.getJournal(ctx.pathParam("qaRunId"))));
    }

    private <T> T readBody(Context ctx, Class<T> type) {
        String body = ctx.body();
        if (body == null || body.isBlank()) {
            throw new BadRequestException("EMPTY_BODY", "Тело запроса пустое, ожидается JSON");
        }
        T value;
        try {
            value = mapper.readValue(body, type);
        } catch (UnrecognizedPropertyException e) {
            throw new BadRequestException("BAD_JSON", "Неизвестное поле: " + e.getPropertyName());
        } catch (MismatchedInputException e) {
            throw new BadRequestException("BAD_JSON", "Неверный тип значения" + fieldOf(e.getPath()));
        } catch (JsonProcessingException e) {
            throw new BadRequestException("BAD_JSON", "Некорректный JSON: " + e.getOriginalMessage());
        }
        if (value == null) {
            throw new BadRequestException("BAD_JSON", "Ожидается JSON-объект");
        }
        return value;
    }

    private static String fieldOf(List<JsonMappingException.Reference> path) {
        if (path == null || path.isEmpty() || path.get(path.size() - 1).getFieldName() == null) {
            return "";
        }
        return " в поле " + path.get(path.size() - 1).getFieldName();
    }
}
