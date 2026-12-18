package ru.hackathon.qaservice.emulator.surveystudio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.hackathon.qaservice.emulator.CompletedSurvey;
import ru.hackathon.qaservice.emulator.EmulationSettings;
import ru.hackathon.qaservice.emulator.EmulatorEvent;
import ru.hackathon.qaservice.emulator.EmulatorException;
import ru.hackathon.qaservice.emulator.EventType;
import ru.hackathon.qaservice.emulator.FailureType;
import ru.hackathon.qaservice.emulator.ResultFields;
import ru.hackathon.qaservice.emulator.Source;
import ru.hackathon.qaservice.emulator.StartedSurvey;
import ru.hackathon.qaservice.emulator.SurveyStartRequest;
import ru.hackathon.qaservice.emulator.SurveyStudioSystem;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Эмулятор Survey Studio.
 * Начинает и завершает тестовое прохождение, формирует результат и возвращает его в "Тет-о-твет".
 * Здесь воспроизводятся сбои NO_CALLBACK, MISSING_PARAM, NO_RESPONSE и DUPLICATE_CALLBACK.
 */
public class SurveyStudioEmulator implements SurveyStudioSystem {

    private static final Logger log = LoggerFactory.getLogger(SurveyStudioEmulator.class);

    /** Сколько максимум "висим" при сбое NO_RESPONSE. Обычно раньше срабатывает тайм-аут "Тет-о-твет". */
    private static final long NO_RESPONSE_HANG_MS = 30_000;

    /** Открытые прохождения: ivId -> данные из запроса начала. */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Clock clock;

    public SurveyStudioEmulator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public StartedSurvey startSurvey(SurveyStartRequest request) {
        if (request.settings().failureType() == FailureType.NO_RESPONSE) {
            log.info("Survey Studio does not answer start request, run {}", request.qaRunId());
            hang();
        }

        String ivId = UUID.randomUUID().toString();
        sessions.put(ivId, new Session(ivId, request));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("profileId", request.profileId());
        return new StartedSurvey(ivId, List.of(event(EventType.SURVEY_STARTED, request, ivId, data)));
    }

    @Override
    public CompletedSurvey completeSurvey(String ivId) {
        Session session = sessions.get(ivId);
        if (session == null) {
            throw new EmulatorException("Survey Studio: неизвестное прохождение ivId=" + ivId);
        }
        EmulationSettings settings = session.request().settings();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put(ResultFields.SURVEY_STATUS, settings.surveyStatus());
        data.put(ResultFields.REWARD_ELIGIBLE, settings.rewardEligible());
        EmulatorEvent completed = event(EventType.SURVEY_COMPLETED, session.request(), ivId, data);
        return new CompletedSurvey(settings.surveyStatus(), settings.rewardEligible(), List.of(completed));
    }

    @Override
    public List<EmulatorEvent> returnResult(String ivId) {
        Session session = sessions.remove(ivId);
        if (session == null) {
            throw new EmulatorException("Survey Studio: неизвестное прохождение ivId=" + ivId);
        }
        SurveyStartRequest request = session.request();
        EmulationSettings settings = request.settings();

        if (settings.failureType() == FailureType.NO_CALLBACK) {
            // сценарий 3: опрос завершён, но событие возврата не формируем
            log.info("Survey Studio skips result return, run {}", request.qaRunId());
            return List.of();
        }

        Map<String, Object> message = buildMessage(session);
        if (settings.failureType() == FailureType.MISSING_PARAM) {
            // сценарий 4: выкидываем из сообщения один обязательный параметр
            message.remove(settings.failureValue());
        }

        int attempts = settings.failureType() == FailureType.DUPLICATE_CALLBACK ? 2 : 1;
        List<EmulatorEvent> events = new ArrayList<>();
        for (int attempt = 1; attempt <= attempts; attempt++) {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("attempt", attempt);
            data.put("message", new LinkedHashMap<>(message));
            events.add(event(EventType.RESULT_SENT, request, ivId, data));
            // "отправка" по ссылке возврата - это просто вызов метода "Тет-о-твет"
            events.addAll(request.returnTo().acceptResult(new LinkedHashMap<>(message)));
        }
        return events;
    }

    private Map<String, Object> buildMessage(Session session) {
        SurveyStartRequest request = session.request();
        Map<String, Object> message = new LinkedHashMap<>();
        message.put(ResultFields.PROJECT_ID, request.projectId());
        message.put(ResultFields.QA_RUN_ID, request.qaRunId());
        message.put(ResultFields.INTERVIEW_UUID, request.interviewUuid());
        message.put(ResultFields.IV_ID, session.ivId());
        message.put(ResultFields.SURVEY_STATUS, request.settings().surveyStatus());
        message.put(ResultFields.REWARD_ELIGIBLE, request.settings().rewardEligible());
        return message;
    }

    /** Имитация зависшей системы: ждём, пока вызывающая сторона не прервёт нас по тайм-ауту. */
    private void hang() {
        try {
            Thread.sleep(NO_RESPONSE_HANG_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new EmulatorException("Survey Studio не ответил на запрос начала прохождения");
    }

    private EmulatorEvent event(EventType type, SurveyStartRequest request, String ivId, Map<String, Object> data) {
        return new EmulatorEvent(type, Source.SURVEY_STUDIO, OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS),
                request.projectId(), request.qaRunId(), request.interviewUuid(), ivId, data);
    }

    private record Session(String ivId, SurveyStartRequest request) {
    }
}
