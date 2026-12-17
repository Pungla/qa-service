package ru.hackathon.qaservice.emulator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ru.hackathon.qaservice.emulator.surveystudio.SurveyStudioEmulator;
import ru.hackathon.qaservice.emulator.tetotvet.TetOtvetEmulator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.hackathon.qaservice.emulator.EventType.INTERVIEW_CREATED;
import static ru.hackathon.qaservice.emulator.EventType.RESULT_ACCEPTED;
import static ru.hackathon.qaservice.emulator.EventType.RESULT_DUPLICATE;
import static ru.hackathon.qaservice.emulator.EventType.RESULT_REJECTED;
import static ru.hackathon.qaservice.emulator.EventType.RESULT_SENT;
import static ru.hackathon.qaservice.emulator.EventType.REWARD_DETERMINED;
import static ru.hackathon.qaservice.emulator.EventType.STATUS_ASSIGNED;
import static ru.hackathon.qaservice.emulator.EventType.SURVEY_COMPLETED;
import static ru.hackathon.qaservice.emulator.EventType.SURVEY_NO_RESPONSE;
import static ru.hackathon.qaservice.emulator.EventType.SURVEY_STARTED;

/**
 * Эмуляторы сами по себе: какие события они выдают в разных настройках.
 */
class EmulatorTest {

    private static final long TIMEOUT_MS = 300;

    private TetOtvetEmulator tetOtvet;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.systemDefaultZone();
        tetOtvet = new TetOtvetEmulator(new SurveyStudioEmulator(clock), TIMEOUT_MS, clock);
    }

    @AfterEach
    void tearDown() {
        tetOtvet.close();
    }

    @Test
    void fullChainWithReward() {
        List<EmulatorEvent> events = run(true, FailureType.NONE, null);

        assertEquals(List.of(INTERVIEW_CREATED, SURVEY_STARTED, SURVEY_COMPLETED, RESULT_SENT,
            RESULT_ACCEPTED, STATUS_ASSIGNED, REWARD_DETERMINED), types(events));
        assertEquals(Source.TET_O_TVET, events.get(0).source());
        assertEquals(Source.SURVEY_STUDIO, events.get(1).source());

        // сообщение возврата содержит все параметры и связывает идентификаторы обеих систем
        Map<?, ?> message = (Map<?, ?>) first(events, RESULT_SENT).data().get("message");
        assertEquals(ResultFields.REQUIRED, List.copyOf(message.keySet()));
        assertEquals("P1", message.get("Project_ID"));
        assertEquals("run-1", message.get("QA_Run_ID"));
        assertEquals(first(events, INTERVIEW_CREATED).interviewUuid(), message.get("InterviewUUID"));
        assertEquals(first(events, SURVEY_STARTED).ivId(), message.get("ivId"));
        assertEquals("completed", message.get("survey_status"));
        assertEquals(true, message.get("reward_eligible"));

        assertEquals("rewarded", first(events, STATUS_ASSIGNED).data().get("status"));
        assertEquals(100, first(events, REWARD_DETERMINED).data().get("amount"));
        assertEquals(true, first(events, REWARD_DETERMINED).data().get("accrued"));
    }

    @Test
    void noRewardWhenNotEligible() {
        List<EmulatorEvent> events = run(false, FailureType.NONE, null);

        assertEquals("no_reward", first(events, STATUS_ASSIGNED).data().get("status"));
        assertEquals(0, first(events, REWARD_DETERMINED).data().get("amount"));
        assertEquals(false, first(events, REWARD_DETERMINED).data().get("accrued"));
    }

    @Test
    void noCallbackMeansNothingAfterCompletion() {
        List<EmulatorEvent> events = run(true, FailureType.NO_CALLBACK, null);

        assertEquals(List.of(INTERVIEW_CREATED, SURVEY_STARTED, SURVEY_COMPLETED), types(events));
    }

    @Test
    void missingParamIsRemovedAndMessageRejected() {
        List<EmulatorEvent> events = run(true, FailureType.MISSING_PARAM, "ivId");

        Map<?, ?> message = (Map<?, ?>) first(events, RESULT_SENT).data().get("message");
        assertFalse(message.containsKey("ivId"));
        assertEquals(List.of(INTERVIEW_CREATED, SURVEY_STARTED, SURVEY_COMPLETED, RESULT_SENT, RESULT_REJECTED),
            types(events));
        assertTrue(first(events, RESULT_REJECTED).data().get("reason").toString().contains("ivId"));
    }

    @Test
    void wrongStatusKeepsAmount() {
        List<EmulatorEvent> events = run(true, FailureType.WRONG_STATUS, "no_reward");

        assertEquals("no_reward", first(events, STATUS_ASSIGNED).data().get("status"));
        assertEquals(100, first(events, REWARD_DETERMINED).data().get("amount"));
    }

    @Test
    void wrongAmount() {
        List<EmulatorEvent> events = run(true, FailureType.WRONG_AMOUNT, "50");

        assertEquals("rewarded", first(events, STATUS_ASSIGNED).data().get("status"));
        assertEquals(50, first(events, REWARD_DETERMINED).data().get("amount"));
    }

    @Test
    void noResponseStopsChainAfterTimeout() {
        long started = System.nanoTime();
        List<EmulatorEvent> events = run(true, FailureType.NO_RESPONSE, null);
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;

        assertEquals(List.of(INTERVIEW_CREATED, SURVEY_NO_RESPONSE), types(events));
        assertTrue(elapsedMs >= TIMEOUT_MS, "ждали меньше тайм-аута: " + elapsedMs);
        assertTrue(elapsedMs < 5_000, "ждали слишком долго: " + elapsedMs);
    }

    @Test
    void duplicateCallbackIsProcessedOnce() {
        List<EmulatorEvent> events = run(true, FailureType.DUPLICATE_CALLBACK, null);

        assertEquals(List.of(INTERVIEW_CREATED, SURVEY_STARTED, SURVEY_COMPLETED,
            RESULT_SENT, RESULT_ACCEPTED, STATUS_ASSIGNED, REWARD_DETERMINED,
            RESULT_SENT, RESULT_DUPLICATE), types(events));
    }

    @Test
    void shouldRejectResultWhenInterviewIdIsMissing() {
        final var events = run(true, FailureType.MISSING_PARAM, "InterviewUUID");

        final var rejection = first(events, RESULT_REJECTED);

        assertEquals("отсутствует обязательный параметр InterviewUUID", rejection.data().get("reason"));
        assertEquals(List.of(INTERVIEW_CREATED, SURVEY_STARTED, SURVEY_COMPLETED,
            RESULT_SENT, RESULT_REJECTED), types(events));
    }

    @Test
    void unknownInterviewIsRejected() {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("Project_ID", "P1");
        message.put("QA_Run_ID", "run-1");
        message.put("InterviewUUID", UUID.randomUUID().toString());
        message.put("ivId", UUID.randomUUID().toString());
        message.put("survey_status", "completed");
        message.put("reward_eligible", true);

        List<EmulatorEvent> events = tetOtvet.acceptResult(message);

        assertEquals(List.of(RESULT_REJECTED), types(events));
        assertEquals("неизвестный InterviewUUID", events.get(0).data().get("reason"));
    }

    private List<EmulatorEvent> run(boolean rewardEligible, FailureType failure, String failureValue) {
        EmulationSettings settings = new EmulationSettings("completed", rewardEligible, failure, failureValue);
        return tetOtvet.runInterview(new InterviewRequest("P1", "run-1", "PR1", settings));
    }

    private static List<EventType> types(List<EmulatorEvent> events) {
        return events.stream().map(EmulatorEvent::type).toList();
    }

    private static EmulatorEvent first(List<EmulatorEvent> events, EventType type) {
        return events.stream().filter(e -> e.type() == type).findFirst().orElseThrow();
    }
}
