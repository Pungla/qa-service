// Простой интерфейс поверх REST API QA-сервиса. Без фреймворков, только fetch.

const state = {
    projectId: null,
    scenarios: [],
    currentRunId: null
};

const el = (id) => document.getElementById(id);

async function api(method, path, body) {
    const options = {method, headers: {}};
    if (body !== undefined) {
        options.headers['Content-Type'] = 'application/json';
        options.body = JSON.stringify(body);
    }
    const response = await fetch(path, options);
    const data = await response.json();
    if (!response.ok) {
        throw new Error(data.message || ('HTTP ' + response.status));
    }
    return data;
}

function escapeHtml(value) {
    if (value === null || value === undefined) {
        return '';
    }
    return String(value)
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;');
}

function formatTime(value) {
    return value ? new Date(value).toLocaleString('ru-RU') : '';
}

function badge(code, text) {
    return `<span class="badge ${escapeHtml(code)}">${escapeHtml(text || code)}</span>`;
}

function showMessage(text, isError) {
    const message = el('form-message');
    message.textContent = text || '';
    message.className = 'message' + (isError ? ' error' : '');
}

function readExpectedAmount() {
    const field = el('expected-amount');
    const text = field.value;
    if (text === '') {
        return null;
    }

    const amount = Number(text);
    if (!/^[0-9]+$/.test(text) || amount > 1_000_000) {
        field.focus();
        throw new Error('Ожидаемая сумма должна быть целым числом от 0 до 1 000 000');
    }
    return amount;
}

// ---------- справочники ----------

async function loadProjects() {
    const projects = await api('GET', '/api/projects');
    el('project').innerHTML = projects
        .map(p => `<option value="${escapeHtml(p.id)}">${escapeHtml(p.id)} - ${escapeHtml(p.name)}</option>`)
        .join('');
    state.projectId = projects.length ? projects[0].id : null;
}

async function loadProfiles() {
    const profiles = await api('GET', '/api/profiles');
    el('profile').innerHTML = profiles
        .map(p => `<option value="${escapeHtml(p.id)}">${escapeHtml(p.id)} - ${escapeHtml(p.name)}</option>`)
        .join('');
}

async function loadScenarios() {
    state.scenarios = await api('GET', `/api/projects/${encodeURIComponent(state.projectId)}/scenarios`);
    el('scenario').innerHTML = state.scenarios
        .map(s => `<option value="${escapeHtml(s.id)}">${escapeHtml(s.id)} - ${escapeHtml(s.name)}</option>`)
        .join('');
    onScenarioChange();
}

function onScenarioChange() {
    const scenario = state.scenarios.find(s => s.id === el('scenario').value);
    if (!scenario) {
        return;
    }
    // ожидаемые значения по умолчанию берём из сценария, их можно поменять перед запуском
    el('expected-status').value = scenario.expected.status;
    el('expected-amount').value = scenario.expected.amount;
    el('scenario-info').textContent = scenario.description
        + '. Сбой: ' + scenario.settings.failureDescription
        + (scenario.settings.failureValue ? ' (' + scenario.settings.failureValue + ')' : '');
}

// ---------- запуски ----------

async function createRun(execute) {
    showMessage('');
    try {
        const expectedAmount = readExpectedAmount();
        const run = await api('POST', '/api/runs', {
            projectId: state.projectId,
            scenarioId: el('scenario').value,
            profileId: el('profile').value,
            expectedStatus: el('expected-status').value,
            expectedAmount
        });
        if (execute) {
            await api('POST', `/api/runs/${run.qaRunId}/execute`);
        }
        await openRun(run.qaRunId);
        await refreshProject();
    } catch (e) {
        showMessage(e.message, true);
    }
}

async function executeCurrent() {
    try {
        await api('POST', `/api/runs/${state.currentRunId}/execute`);
        await openRun(state.currentRunId);
        await refreshProject();
    } catch (e) {
        alert(e.message);
    }
}

async function repeatCurrent() {
    try {
        const run = await api('POST', `/api/runs/${state.currentRunId}/repeat`);
        await openRun(run.qaRunId);
        await refreshProject();
    } catch (e) {
        alert(e.message);
    }
}

async function openRun(runId) {
    state.currentRunId = runId;
    const [run, journal] = await Promise.all([
        api('GET', `/api/runs/${runId}`),
        api('GET', `/api/runs/${runId}/journal`)
    ]);
    el('run-view').hidden = false;
    el('run-id').textContent = run.qaRunId;
    el('btn-execute').disabled = run.status !== 'PENDING';
    el('btn-repeat').disabled = run.status === 'PENDING';

    el('run-summary').innerHTML = `
        <dl class="run-info">
            <dt>Статус</dt><dd>${badge(run.status, run.statusText)}</dd>
            <dt>Сценарий</dt><dd>${escapeHtml(run.scenarioId)} - ${escapeHtml(run.scenarioName)}</dd>
            <dt>Профиль</dt><dd>${escapeHtml(run.profileId)}</dd>
            <dt>Сбой</dt><dd>${escapeHtml(run.settings.failureDescription)}</dd>
            <dt>Ожидалось</dt><dd>${escapeHtml(run.expected.status)}, ${escapeHtml(run.expected.amount)}</dd>
            <dt>Фактически</dt><dd>${escapeHtml(run.actual.status ?? '-')}, ${escapeHtml(run.actual.amount ?? '-')}</dd>
            <dt>InterviewUUID / ivId</dt><dd class="mono">${escapeHtml(run.actual.interviewUuid ?? '-')} / ${escapeHtml(run.actual.ivId ?? '-')}</dd>
            <dt>Этап первой ошибки</dt><dd>${escapeHtml(run.errorStageName ?? '-')}</dd>
            ${run.repeatedFrom ? `<dt>Повтор запуска</dt><dd class="mono">${escapeHtml(run.repeatedFrom)}</dd>` : ''}
        </dl>`;

    el('run-errors').innerHTML = run.errors.length === 0
        ? '<p class="hint">Ошибок нет</p>'
        : '<ul>' + run.errors.map(e =>
            `<li><b>${escapeHtml(e.stageName)}</b> [${escapeHtml(e.code)}]: <span class="error-text">${escapeHtml(e.message)}</span>
             (ожидалось: ${escapeHtml(e.expected)}, получено: ${escapeHtml(e.actual)})</li>`).join('') + '</ul>';

    el('journal').querySelector('tbody').innerHTML = journal.entries.map(e => `
        <tr>
            <td>${e.seq}</td>
            <td class="small">${formatTime(e.time)}</td>
            <td>${escapeHtml(e.stageName)}</td>
            <td>${escapeHtml(e.sourceName)}</td>
            <td>${escapeHtml(e.expected)}</td>
            <td>${escapeHtml(e.actual)}${e.error ? `<div class="error-text">${escapeHtml(e.error)}</div>` : ''}</td>
            <td>${badge(e.result, e.resultText)}</td>
        </tr>`).join('');
}

// ---------- история и сводка ----------

async function refreshProject() {
    const [history, summary] = await Promise.all([
        api('GET', `/api/projects/${encodeURIComponent(state.projectId)}/runs`),
        api('GET', `/api/projects/${encodeURIComponent(state.projectId)}/summary`)
    ]);

    el('history-table').querySelector('tbody').innerHTML = history.runs.map(r => `
        <tr class="clickable" data-run="${escapeHtml(r.qaRunId)}">
            <td class="small">${formatTime(r.createdAt)}</td>
            <td>${escapeHtml(r.scenarioId)} - ${escapeHtml(r.scenarioName)}</td>
            <td>${badge(r.status, r.statusText)}</td>
            <td>${escapeHtml(r.expectedStatus)}, ${escapeHtml(r.expectedAmount)}</td>
            <td>${escapeHtml(r.actualStatus ?? '-')}, ${escapeHtml(r.actualAmount ?? '-')}</td>
            <td>${escapeHtml(r.errorStageName ?? '')}</td>
            <td class="mono small">${escapeHtml(r.qaRunId)}</td>
        </tr>`).join('');
    el('history-table').querySelectorAll('tr.clickable').forEach(row =>
        row.addEventListener('click', () => openRun(row.dataset.run)));

    el('counters').innerHTML = `
        <div class="counter">Всего запусков<b>${summary.total}</b></div>
        <div class="counter">Успешно<b>${summary.success}</b></div>
        <div class="counter">Ошибка<b>${summary.error}</b></div>
        <div class="counter">Ожидает проверки<b>${summary.pending}</b></div>`;

    el('summary-errors').querySelector('tbody').innerHTML = summary.errors.map(e => `
        <tr class="clickable" data-run="${escapeHtml(e.qaRunId)}">
            <td class="mono small">${escapeHtml(e.qaRunId)}</td>
            <td>${escapeHtml(e.scenarioId)}</td>
            <td>${escapeHtml(e.stageName)}</td>
            <td>${escapeHtml(e.code)}</td>
            <td>${escapeHtml(e.message)}</td>
        </tr>`).join('');
    el('summary-errors').querySelectorAll('tr.clickable').forEach(row =>
        row.addEventListener('click', () => openRun(row.dataset.run)));
}

// ---------- старт ----------

async function init() {
    el('scenario').addEventListener('change', onScenarioChange);
    el('project').addEventListener('change', async () => {
        state.projectId = el('project').value;
        await loadScenarios();
        await refreshProject();
    });
    el('btn-create').addEventListener('click', () => createRun(false));
    el('btn-create-run').addEventListener('click', () => createRun(true));
    el('btn-execute').addEventListener('click', executeCurrent);
    el('btn-repeat').addEventListener('click', repeatCurrent);

    try {
        await Promise.all([loadProjects(), loadProfiles()]);
        await loadScenarios();
        await refreshProject();
    } catch (e) {
        showMessage('Не удалось загрузить данные: ' + e.message, true);
    }
}

init();
