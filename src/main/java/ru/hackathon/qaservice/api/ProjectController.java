package ru.hackathon.qaservice.api;

import io.javalin.http.Context;
import ru.hackathon.qaservice.api.dto.HistoryResponse;
import ru.hackathon.qaservice.api.dto.ScenarioResponse;
import ru.hackathon.qaservice.api.dto.SummaryResponse;
import ru.hackathon.qaservice.qa.QaService;

/**
 * Проекты: справочники, история запусков и сводка.
 */
public class ProjectController {

    private final QaService qaService;

    public ProjectController(QaService qaService) {
        this.qaService = qaService;
    }

    /** GET /api/projects */
    public void listProjects(Context ctx) {
        ctx.json(qaService.listProjects());
    }

    /** GET /api/projects/{projectId}/scenarios */
    public void listScenarios(Context ctx) {
        ctx.json(qaService.listScenarios(ctx.pathParam("projectId")).stream().map(ScenarioResponse::from).toList());
    }

    /** GET /api/profiles */
    public void listProfiles(Context ctx) {
        ctx.json(qaService.listProfiles());
    }

    /** GET /api/projects/{projectId}/runs */
    public void history(Context ctx) {
        String projectId = ctx.pathParam("projectId");
        ctx.json(HistoryResponse.from(projectId, qaService.getHistory(projectId)));
    }

    /** GET /api/projects/{projectId}/summary */
    public void summary(Context ctx) {
        ctx.json(SummaryResponse.from(qaService.getSummary(ctx.pathParam("projectId"))));
    }
}
