-- Справочные данные для проверки сервиса.
-- ON CONFLICT DO NOTHING: при повторном старте ничего не дублируется и не перезаписывается.

INSERT INTO project (id, name, description) VALUES
    ('P1', 'Тестовый проект P1', 'Синтетический проект для проверки цепочки Survey Studio и «Тет-о-твет»')
ON CONFLICT DO NOTHING;

INSERT INTO test_profile (id, name, description) VALUES
    ('PR1', 'Тестовый респондент 1', 'Синтетический профиль: 30 лет, Москва'),
    ('PR2', 'Тестовый респондент 2', 'Синтетический профиль: 45 лет, Казань')
ON CONFLICT DO NOTHING;

-- S1-S5B - обязательные сценарии из ТЗ (сценарий 5 разбит на два: S5A и S5B).
-- S6 и S7 - дополнительное задание (нет ответа эмулятора, повторная передача события).
INSERT INTO scenario (id, project_id, name, description,
                      survey_status, reward_eligible, failure_type, failure_value,
                      expected_survey_status, expected_status, expected_amount) VALUES
    ('S1', 'P1', 'Успешное прохождение с вознаграждением',
     'Опрос завершён, reward_eligible = true, возврат содержит все параметры. Ожидается rewarded и 100',
     'completed', TRUE, 'NONE', NULL, 'completed', 'rewarded', 100),
    ('S2', 'P1', 'Завершение без вознаграждения',
     'Опрос завершён, reward_eligible = false, возврат корректный. Ожидается no_reward и 0',
     'completed', FALSE, 'NONE', NULL, 'completed', 'no_reward', 0),
    ('S3', 'P1', 'Ошибка возврата',
     'Опрос завершён, но Survey Studio не формирует событие возврата в «Тет-о-твет»',
     'completed', TRUE, 'NO_CALLBACK', NULL, 'completed', 'rewarded', 100),
    ('S4', 'P1', 'Ошибка передачи параметров',
     'Событие возврата сформировано, но в нём нет обязательного параметра ivId',
     'completed', TRUE, 'MISSING_PARAM', 'ivId', 'completed', 'rewarded', 100),
    ('S5A', 'P1', 'Несоответствие статуса',
     '«Тет-о-твет» возвращает no_reward и 100, а ожидается rewarded и 100',
     'completed', TRUE, 'WRONG_STATUS', 'no_reward', 'completed', 'rewarded', 100),
    ('S5B', 'P1', 'Несоответствие суммы',
     '«Тет-о-твет» возвращает rewarded и 50, а ожидается rewarded и 100',
     'completed', TRUE, 'WRONG_AMOUNT', '50', 'completed', 'rewarded', 100),
    ('S6', 'P1', 'Нет ответа Survey Studio (доп. задание)',
     'Survey Studio не отвечает на запрос начала прохождения, «Тет-о-твет» не дожидается ответа',
     'completed', TRUE, 'NO_RESPONSE', NULL, 'completed', 'rewarded', 100),
    ('S7', 'P1', 'Повторная передача возврата (доп. задание)',
     'Survey Studio отправляет событие возврата два раза в рамках одного прохождения',
     'completed', TRUE, 'DUPLICATE_CALLBACK', NULL, 'completed', 'rewarded', 100)
ON CONFLICT DO NOTHING;
