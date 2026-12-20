package ru.hackathon.qaservice.emulator.tetotvet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import ru.hackathon.qaservice.emulator.CompletedSurvey;
import ru.hackathon.qaservice.emulator.EmulationSettings;
import ru.hackathon.qaservice.emulator.EmulatorEvent;
import ru.hackathon.qaservice.emulator.EmulatorException;
import ru.hackathon.qaservice.emulator.EventType;
import ru.hackathon.qaservice.emulator.FailureType;
import ru.hackathon.qaservice.emulator.InterviewRequest;
import ru.hackathon.qaservice.emulator.ResultFields;
import ru.hackathon.qaservice.emulator.ResultReceiver;
import ru.hackathon.qaservice.emulator.Source;
import ru.hackathon.qaservice.emulator.StartedSurvey;
import ru.hackathon.qaservice.emulator.SurveyStartRequest;
import ru.hackathon.qaservice.emulator.SurveyStudioSystem;
import ru.hackathon.qaservice.emulator.TetOtvetSystem;

/**
 * Эмулятор онлайн-панели "Тет-о-твет". Создаёт InterviewUUID, направляет респондента в Survey Studio, принимает возврат результата и по учебным
 * правилам определяет статус и вознаграждение. Здесь воспроизводятся сбои WRONG_STATUS и WRONG_AMOUNT.
 */
public class TetOtvetEmulator implements TetOtvetSystem, ResultReceiver, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(TetOtvetEmulator.class);

    /**
     * Учебное правило: при вознаграждении начисляется 100 условных единиц.
     */
    public static final int REWARD_AMOUNT = 100;
    public static final String STATUS_REWARDED = "rewarded";
    public static final String STATUS_NO_REWARD = "no_reward";
    private static final String SURVEY_COMPLETED = "completed";

    private final SurveyStudioSystem surveyStudio;
    private final long responseTimeoutMs;
    private final Clock clock;

    /**
     * Прохождения, которые сейчас идут: InterviewUUID -> состояние.
     */
    private final Map<String, Interview> interviews = new ConcurrentHashMap<>();

    /**
     * Через этот пул ходим в Survey Studio, чтобы можно было не ждать ответа дольше тайм-аута.
     */
    private final ExecutorService executor = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "tetotvet-call");
        thread.setDaemon(true);
        return thread;
    });

    public TetOtvetEmulator(SurveyStudioSystem surveyStudio, long responseTimeoutMs, Clock clock) {
        this.surveyStudio = surveyStudio;
        this.responseTimeoutMs = responseTimeoutMs;
        this.clock = clock;
    }

    @Override
    public List<EmulatorEvent> runInterview(InterviewRequest request) {
        Interview interview = new Interview(UUID.randomUUID().toString(), request);
        interviews.put(interview.uuid, interview);
        List<EmulatorEvent> events = new ArrayList<>();
        try {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("profileId", request.profileId());
            events.add(event(EventType.INTERVIEW_CREATED, interview, data));

            // 1. направляем респондента в Survey Studio и ждём ответ не дольше тайм-аута
            SurveyStartRequest startRequest = new SurveyStartRequest(request.projectId(), request.qaRunId(),
                request.profileId(), interview.uuid, request.settings(), this);
            StartedSurvey started;
            try {
                started = callWithTimeout(() -> surveyStudio.startSurvey(startRequest));
            } catch (TimeoutException e) {
                events.add(noResponse(interview, "нет ответа за " + responseTimeoutMs + " мс"));
                return events;
            } catch (EmulatorException e) {
                events.add(noResponse(interview, e.getMessage()));
                return events;
            }
            interview.ivId = started.ivId();
            events.addAll(started.events());

            // 2. респондент проходит опрос
            CompletedSurvey completed = surveyStudio.completeSurvey(started.ivId());
            events.addAll(completed.events());

            // 3. Survey Studio возвращает результат, сюда же попадут события нашей обработки
            events.addAll(surveyStudio.returnResult(started.ivId()));
            return events;
        } finally {
            interviews.remove(interview.uuid);
        }
    }

    @Override
    public List<EmulatorEvent> acceptResult(Map<String, Object> message) {
        final var interviewId = message.get(ResultFields.INTERVIEW_UUID);
        final var interview = interviewId instanceof String id
            ? interviews.get(id)
            : null;

        String problem = validate(message, interview);
        if (problem != null) {
            log.info("Tet-o-tvet rejects result message: {}", problem);
            return List.of(rejected(message, interview, problem));
        }

        if (!interview.processed.compareAndSet(false, true)) {
            // повтор по уже обработанному прохождению: второй раз не начисляем
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("reason", "прохождение уже обработано, повторное сообщение проигнорировано");
            return List.of(event(EventType.RESULT_DUPLICATE, interview, data));
        }

        List<EmulatorEvent> events = new ArrayList<>();
        events.add(event(EventType.RESULT_ACCEPTED, interview, Map.of()));

        // учебные правила из п. 2.4 ТЗ
        boolean completed = SURVEY_COMPLETED.equals(message.get(ResultFields.SURVEY_STATUS));
        boolean eligible = Boolean.TRUE.equals(message.get(ResultFields.REWARD_ELIGIBLE));
        String status = completed && eligible
            ? STATUS_REWARDED
            : STATUS_NO_REWARD;
        int amount = STATUS_REWARDED.equals(status)
            ? REWARD_AMOUNT
            : 0;

        // воспроизводимые сбои сценария 5 меняют только фактический результат
        EmulationSettings settings = interview.request.settings();
        if (settings.failureType() == FailureType.WRONG_STATUS) {
            status = settings.failureValue();
        } else if (settings.failureType() == FailureType.WRONG_AMOUNT) {
            amount = Integer.parseInt(settings.failureValue());
        }

        Map<String, Object> statusData = new LinkedHashMap<>();
        statusData.put("status", status);
        events.add(event(EventType.STATUS_ASSIGNED, interview, statusData));

        Map<String, Object> rewardData = new LinkedHashMap<>();
        rewardData.put("amount", amount);
        rewardData.put("accrued", amount > 0);
        events.add(event(EventType.REWARD_DETERMINED, interview, rewardData));
        return events;
    }

    /**
     * Собственная проверка сообщения внутри "Тет-о-твет". QA-сервис на её результат не опирается и проверяет параметры сам.
     *
     * @return описание проблемы или null, если сообщение можно обрабатывать
     */
    private static String validate(Map<String, Object> message, Interview interview) {
        for (String field : ResultFields.REQUIRED) {
            Object value = message.get(field);
            if (value == null) {
                return "отсутствует обязательный параметр " + field;
            }
            if (value instanceof String text && text.isBlank()) {
                return "пустой параметр " + field;
            }
        }
        if (!(message.get(ResultFields.REWARD_ELIGIBLE) instanceof Boolean)) {
            return "reward_eligible должен быть true или false";
        }
        if (interview == null) {
            return "неизвестный InterviewUUID";
        }
        if (!interview.request.qaRunId().equals(message.get(ResultFields.QA_RUN_ID))) {
            return "QA_Run_ID не совпадает с прохождением";
        }
        if (!interview.request.projectId().equals(message.get(ResultFields.PROJECT_ID))) {
            return "Project_ID не совпадает с прохождением";
        }
        if (interview.ivId != null && !interview.ivId.equals(message.get(ResultFields.IV_ID))) {
            return "ivId не совпадает с прохождением";
        }
        final var settings = interview.request.settings();
        if (!settings.surveyStatus().equals(message.get(ResultFields.SURVEY_STATUS))) {
            return "survey_status не совпадает с результатом опроса";
        }
        if (!Boolean.valueOf(settings.rewardEligible()).equals(message.get(ResultFields.REWARD_ELIGIBLE))) {
            return "reward_eligible не совпадает с настройками сценария";
        }
        return null;
    }

    private <T> T callWithTimeout(Callable<T> call) throws TimeoutException {
        Future<T> future = executor.submit(call);
        try {
            return future.get(responseTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw e;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new EmulatorException("ошибка вызова Survey Studio: " + e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EmulatorException("ожидание ответа Survey Studio прервано");
        }
    }

    private EmulatorEvent noResponse(Interview interview, String reason) {
        log.info("Tet-o-tvet got no response from Survey Studio, run {}", interview.request.qaRunId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reason", reason);
        data.put("timeoutMs", responseTimeoutMs);
        return event(EventType.SURVEY_NO_RESPONSE, interview, data);
    }

    private EmulatorEvent rejected(Map<String, Object> message, Interview interview, String reason) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reason", reason);
        if (interview != null) {
            return event(EventType.RESULT_REJECTED, interview, data);
        }
        // прохождение не нашли, поэтому идентификаторы берём из самого сообщения
        return new EmulatorEvent(EventType.RESULT_REJECTED, Source.TET_O_TVET, now(),
            asText(message.get(ResultFields.PROJECT_ID)), asText(message.get(ResultFields.QA_RUN_ID)),
            asText(message.get(ResultFields.INTERVIEW_UUID)), asText(message.get(ResultFields.IV_ID)), data);
    }

    private EmulatorEvent event(EventType type, Interview interview, Map<String, Object> data) {
        return new EmulatorEvent(type, Source.TET_O_TVET, now(), interview.request.projectId(),
            interview.request.qaRunId(), interview.uuid, interview.ivId, data);
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
    }

    private static String asText(Object value) {
        return value == null
            ? null
            : value.toString();
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }

    /**
     * Состояние одного прохождения внутри "Тет-о-твет".
     */
    private static final class Interview {
        private final String uuid;
        private final InterviewRequest request;
        private volatile String ivId;
        private final AtomicBoolean processed = new AtomicBoolean(false);

        private Interview(String uuid, InterviewRequest request) {
            this.uuid = uuid;
            this.request = request;
        }
    }
}
