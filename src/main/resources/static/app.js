'use strict';

const SOURCE_LABELS = {
    AI_ANALYSIS: 'Analyse IA',
    AI_REANALYSIS: 'Nouvelle analyse IA',
    USER_CORRECTION: 'Corrigé par vous',
};
// referencePercent: ANSES 2016 intake references for adults, as a share of calories.
const MACROS = [
    {key: 'carbsGrams', label: 'Glucides', kcalPerGram: 4, className: 'carbs', referencePercent: [40, 55]},
    {key: 'fatGrams', label: 'Lipides', kcalPerGram: 9, className: 'fat', referencePercent: [35, 40]},
    {key: 'proteinGrams', label: 'Protéines', kcalPerGram: 4, className: 'protein', referencePercent: [10, 20]},
];
const HISTORY_PAGE_SIZE = 12;
const SUMMARY_DAYS = 7;
const SVG_NS = 'http://www.w3.org/2000/svg';

const $ = (id) => document.getElementById(id);

const state = {meal: null, historyPage: 0, statsDays: 7, goal: null};


async function api(path, options = {}) {
    const response = await fetch(path, options);
    if (response.status === 204) {
        return null;
    }
    const body = await response.json().catch(() => null);
    if (!response.ok) {
        throw new Error(body?.detail || body?.title || `Erreur ${response.status}`);
    }
    return body;
}

function sendJson(method, path, payload) {
    return api(path, {
        method,
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify(payload),
    });
}

function element(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
}

function formatGrams(value) {
    return `${Number(value).toLocaleString('fr-FR', {maximumFractionDigits: 1})} g`;
}

function formatDateTime(isoLocalDateTime) {
    return new Date(isoLocalDateTime).toLocaleString('fr-FR', {
        weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit',
    });
}

function isoDate(date) {
    const local = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
    return local.toISOString().slice(0, 10);
}

function nowForDateTimeInput() {
    const now = new Date();
    return new Date(now.getTime() - now.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}

function toast(message, isError = false) {
    const box = $('toast');
    box.textContent = message;
    box.classList.toggle('error', isError);
    box.hidden = false;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { box.hidden = true; }, isError ? 7000 : 3500);
}

async function whileBusy(button, busyLabel, action) {
    const label = button.textContent;
    button.disabled = true;
    button.textContent = busyLabel;
    try {
        await action();
    } catch (error) {
        toast(error.message, true);
    } finally {
        button.disabled = false;
        button.textContent = label;
    }
}


function setUpUpload() {
    const form = $('upload-form');
    const input = form.elements.photo;
    form.elements.eatenAt.value = nowForDateTimeInput();

    input.addEventListener('change', () => {
        const file = input.files[0];
        $('upload-preview').hidden = !file;
        $('upload-hint').hidden = Boolean(file);
        if (file) $('upload-preview').src = URL.createObjectURL(file);
    });

    form.addEventListener('submit', (event) => {
        event.preventDefault();
        const data = new FormData(form);
        if (!data.get('eatenAt')) data.delete('eatenAt');
        whileBusy(form.querySelector('button'), 'Analyse en cours…', async () => {
            const meal = await api('/api/meals', {method: 'POST', body: data});
            form.reset();
            form.elements.eatenAt.value = nowForDateTimeInput();
            $('upload-preview').hidden = true;
            $('upload-hint').hidden = false;
            openMeal(meal);
            await refreshLists();
            toast('Repas analysé.');
        });
    });
}


function openMeal(meal) {
    if (location.hash !== `#meal-${meal.id}`) {
        history.replaceState(null, '', `#meal-${meal.id}`);
    }
    showMeal(meal);
    $('meal').scrollIntoView({behavior: 'smooth', block: 'start'});
}

function showMeal(meal) {
    state.meal = meal;
    const current = meal.current;
    $('meal').hidden = false;
    $('meal-photo').src = `/api/meals/${meal.id}/photo`;
    $('meal-source').textContent = SOURCE_LABELS[current.source];
    $('meal-source').dataset.source = current.source;
    $('meal-date').textContent = formatDateTime(meal.eatenAt);
    $('meal-dish').textContent = current.dishName;
    $('meal-kcal').textContent = current.kilocalories.toLocaleString('fr-FR');
    renderMacros(current);
    renderIngredients(current.ingredients);
    renderHint(current);
    renderAnalyses(meal.analyses);
    $('reanalysis-form').hidden = true;
    $('correction-form').hidden = true;
}

function calorieShares(nutrients) {
    const totalKcal = MACROS.reduce((sum, macro) => sum + Number(nutrients[macro.key]) * macro.kcalPerGram, 0);
    return MACROS.map((macro) => {
        const macroGrams = Number(nutrients[macro.key]);
        const share = totalKcal > 0 ? Math.round((macroGrams * macro.kcalPerGram / totalKcal) * 100) : 0;
        return {macro, grams: macroGrams, share};
    });
}

function renderMacros(analysis) {
    const container = $('meal-macros');
    container.replaceChildren();
    for (const {macro, grams, share} of calorieShares(analysis)) {
        const row = element('div', `macro ${macro.className}`);
        row.append(element('span', 'macro-label', macro.label), element('span', 'macro-value', formatGrams(grams)));
        const bar = element('div', 'bar');
        const fill = element('div', 'fill');
        fill.style.width = `${share}%`;
        bar.append(fill);
        row.append(bar, element('span', 'macro-share', `${share} % des kcal`));
        container.append(row);
    }
}

function renderIngredients(ingredients) {
    const list = $('meal-ingredients');
    list.replaceChildren();
    if (ingredients.length === 0) {
        list.append(element('li', 'muted', 'Aucun ingrédient identifié'));
        return;
    }
    for (const ingredient of ingredients) {
        const item = element('li');
        item.append(element('span', null, ingredient.name), element('span', 'muted', formatGrams(ingredient.grams)));
        list.append(item);
    }
}

function renderHint(analysis) {
    const hint = $('meal-hint');
    hint.hidden = !analysis.userHint;
    hint.textContent = analysis.userHint ? `Votre indication : « ${analysis.userHint} »` : '';
}

function renderAnalyses(analyses) {
    $('analysis-count').textContent = analyses.length;
    const list = $('analysis-list');
    list.replaceChildren();
    for (const analysis of [...analyses].reverse()) {
        const item = element('li');
        const title = element('p');
        title.append(
            element('span', 'badge', SOURCE_LABELS[analysis.source]),
            ` ${analysis.dishName} · ${analysis.kilocalories} kcal`);
        title.querySelector('.badge').dataset.source = analysis.source;
        item.append(title);
        const detail = `${formatGrams(analysis.carbsGrams)} glucides · ${formatGrams(analysis.fatGrams)} lipides · `
            + `${formatGrams(analysis.proteinGrams)} protéines — ${new Date(analysis.createdAt).toLocaleString('fr-FR')}`;
        item.append(element('p', 'muted', detail));
        if (analysis.userHint) item.append(element('p', 'hint', `Indication : « ${analysis.userHint} »`));
        list.append(item);
    }
}

function setUpMealActions() {
    $('btn-wrong').addEventListener('click', () => {
        $('correction-form').hidden = true;
        $('reanalysis-form').hidden = !$('reanalysis-form').hidden;
        $('reanalysis-form').elements.hint.focus();
    });

    $('btn-edit').addEventListener('click', () => {
        const form = $('correction-form');
        const current = state.meal.current;
        $('reanalysis-form').hidden = true;
        form.hidden = !form.hidden;
        form.elements.dishName.value = current.dishName;
        for (const macro of MACROS) form.elements[macro.key].value = current[macro.key];
    });

    $('reanalysis-form').addEventListener('submit', (event) => {
        event.preventDefault();
        const form = event.target;
        whileBusy(form.querySelector('button'), 'Nouvelle analyse…', async () => {
            const meal = await sendJson('POST', `/api/meals/${state.meal.id}/reanalysis`, {hint: form.elements.hint.value});
            form.reset();
            showMeal(meal);
            await refreshLists();
            toast('Nouvelle analyse enregistrée.');
        });
    });

    $('correction-form').addEventListener('submit', (event) => {
        event.preventDefault();
        const form = event.target;
        const payload = {dishName: form.elements.dishName.value};
        for (const macro of MACROS) payload[macro.key] = Number(form.elements[macro.key].value);
        whileBusy(form.querySelector('button'), 'Enregistrement…', async () => {
            const meal = await sendJson('POST', `/api/meals/${state.meal.id}/corrections`, payload);
            showMeal(meal);
            await refreshLists();
            toast('Correction enregistrée, calories recalculées.');
        });
    });

    $('btn-delete').addEventListener('click', (event) => {
        if (!confirm(`Supprimer « ${state.meal.current.dishName} » et sa photo ?`)) return;
        whileBusy(event.target, 'Suppression…', async () => {
            await api(`/api/meals/${state.meal.id}`, {method: 'DELETE'});
            state.meal = null;
            $('meal').hidden = true;
            history.replaceState(null, '', location.pathname);
            await refreshLists();
            toast('Repas supprimé.');
        });
    });
}

async function openMealFromHash() {
    const match = /^#meal-(\d+)$/.exec(location.hash);
    if (!match) return;
    try {
        showMeal(await api(`/api/meals/${match[1]}`));
    } catch (error) {
        toast(error.message, true);
    }
}


async function loadHistory(reset) {
    if (reset) state.historyPage = 0;
    const page = await api(`/api/meals?page=${state.historyPage}&size=${HISTORY_PAGE_SIZE}`);
    const grid = $('history-grid');
    if (reset) grid.replaceChildren();
    for (const meal of page.content) grid.append(historyCard(meal));
    $('history-empty').hidden = page.page.totalElements > 0;
    $('history-more').hidden = state.historyPage + 1 >= page.page.totalPages;
}

function historyCard(meal) {
    const card = element('button', 'meal-card');
    card.type = 'button';
    const photo = element('img');
    photo.src = `/api/meals/${meal.id}/photo`;
    photo.alt = meal.dishName;
    photo.loading = 'lazy';
    const body = element('div', 'meal-card-body');
    body.append(
        element('strong', null, meal.dishName),
        element('span', 'kcal-chip', `${meal.kilocalories} kcal`),
        element('span', 'muted', formatDateTime(meal.eatenAt)));
    if (meal.analysisCount > 1) body.append(element('span', 'muted', `${meal.analysisCount} analyses`));
    card.append(photo, body);
    card.addEventListener('click', async () => {
        try {
            openMeal(await api(`/api/meals/${meal.id}`));
        } catch (error) {
            toast(error.message, true);
        }
    });
    return card;
}

function setUpHistory() {
    $('history-more').addEventListener('click', (event) => {
        state.historyPage += 1;
        whileBusy(event.target, 'Chargement…', () => loadHistory(false));
    });
}


async function loadStats() {
    const to = new Date();
    const from = new Date(to);
    from.setDate(to.getDate() - (state.statsDays - 1));
    const days = await api(`/api/stats/daily?from=${isoDate(from)}&to=${isoDate(to)}`);
    renderChart(days);
    renderSummary(days);
}

function svg(tag, attributes, text) {
    const node = document.createElementNS(SVG_NS, tag);
    for (const [name, value] of Object.entries(attributes)) node.setAttribute(name, value);
    if (text !== undefined) node.textContent = text;
    return node;
}

function renderChart(days) {
    const chart = $('chart');
    chart.replaceChildren();
    const width = 720, height = 240, top = 24, bottom = 32, left = 8, right = 8;
    const plotHeight = height - top - bottom;
    const maxKcal = Math.max(800, state.goal ?? 0, ...days.map((day) => day.kilocalories));
    const slot = (width - left - right) / days.length;
    const barWidth = Math.max(4, slot * 0.6);
    const labelEvery = days.length > 10 ? 5 : 1;

    chart.append(svg('line', {x1: left, x2: width - right, y1: top + plotHeight, y2: top + plotHeight, class: 'axis'}));
    days.forEach((day, index) => {
        const barHeight = (day.kilocalories / maxKcal) * plotHeight;
        const x = left + index * slot + (slot - barWidth) / 2;
        const y = top + plotHeight - barHeight;
        const bar = svg('rect', {x, y, width: barWidth, height: Math.max(barHeight, 0), rx: 3, class: 'bar-kcal'});
        bar.append(svg('title', {}, `${day.date} : ${day.kilocalories} kcal, ${day.mealCount} repas`));
        chart.append(bar);
        if (day.kilocalories > 0 && days.length <= 10) {
            chart.append(svg('text', {x: x + barWidth / 2, y: y - 6, class: 'bar-value'}, day.kilocalories));
        }
        if (index % labelEvery === 0 || index === days.length - 1) {
            const label = new Date(`${day.date}T00:00:00`).toLocaleDateString('fr-FR', {weekday: 'short', day: 'numeric'});
            chart.append(svg('text', {x: x + barWidth / 2, y: height - 10, class: 'bar-label'}, label));
        }
    });
    if (state.goal) {
        const y = top + plotHeight - (state.goal / maxKcal) * plotHeight;
        chart.append(svg('line', {x1: left, x2: width - right, y1: y, y2: y, class: 'goal-line'}));
        chart.append(svg('text', {x: width - right, y: y - 5, class: 'goal-label'},
            `objectif ${state.goal.toLocaleString('fr-FR')} kcal`));
    }
}

function renderSummary(days) {
    const daysWithMeals = days.filter((day) => day.mealCount > 0);
    if (daysWithMeals.length === 0) {
        $('stats-summary').textContent = 'Pas encore de repas sur cette période.';
        return;
    }
    const totalKcal = daysWithMeals.reduce((sum, day) => sum + day.kilocalories, 0);
    const meals = daysWithMeals.reduce((sum, day) => sum + day.mealCount, 0);
    const average = Math.round(totalKcal / daysWithMeals.length);
    $('stats-summary').textContent =
        `${meals} repas · ${totalKcal.toLocaleString('fr-FR')} kcal au total · `
        + `${average.toLocaleString('fr-FR')} kcal en moyenne par jour avec repas`;
}

function setUpStats() {
    for (const button of document.querySelectorAll('#stats .toggle button')) {
        button.addEventListener('click', () => {
            document.querySelectorAll('#stats .toggle button').forEach((other) => other.classList.remove('active'));
            button.classList.add('active');
            state.statsDays = Number(button.dataset.days);
            loadStats().catch((error) => toast(error.message, true));
        });
    }
}


async function loadSummary() {
    const summary = await api(`/api/stats/summary?days=${SUMMARY_DAYS}`);
    $('summary-period').textContent = `Aujourd'hui et les ${SUMMARY_DAYS} derniers jours `
        + `(${formatDay(summary.from)} – ${formatDay(summary.to)})`;
    renderToday(summary.today);
    renderAverage(summary);
    renderCalorieSplit(summary);
    renderFavoriteDish(summary.favoriteDish);
}

function formatDay(isoDate) {
    return new Date(`${isoDate}T00:00:00`).toLocaleDateString('fr-FR', {day: 'numeric', month: 'short'});
}

function plural(count, word) {
    return `${count} ${word}${count > 1 ? 's' : ''}`;
}

function renderToday(today) {
    const meals = today.mealCount > 0 ? `${today.mealCount} repas aujourd'hui` : 'Aucun repas enregistré aujourd\'hui';
    $('today-kcal').textContent = today.kilocalories.toLocaleString('fr-FR');
    $('today-goal').textContent = state.goal ? `/ ${state.goal.toLocaleString('fr-FR')} ` : '';
    $('today-progress').hidden = !state.goal;
    if (!state.goal) {
        $('today-detail').textContent = meals;
        return;
    }
    const percent = Math.round((today.kilocalories / state.goal) * 100);
    const progress = $('today-progress');
    progress.classList.toggle('over', percent > 100);
    progress.firstElementChild.style.width = `${Math.min(percent, 100)}%`;
    const remaining = state.goal - today.kilocalories;
    const position = remaining >= 0
        ? `reste ${remaining.toLocaleString('fr-FR')} kcal`
        : `objectif dépassé de ${(-remaining).toLocaleString('fr-FR')} kcal`;
    $('today-detail').textContent = `${percent} % de l'objectif · ${position} · ${meals}`;
}

function renderAverage(summary) {
    const hasMeals = summary.mealCount > 0;
    $('average-kcal').textContent = hasMeals ? summary.averageDailyKilocalories.toLocaleString('fr-FR') : '—';
    $('average-detail').textContent = hasMeals
        ? `sur ${plural(summary.daysWithMeals, 'jour')} avec repas · ${summary.mealCount} repas au total`
        : `Aucun repas sur ${SUMMARY_DAYS} jours`;
}

function renderCalorieSplit(summary) {
    const bar = $('calorie-split');
    const legend = $('calorie-legend');
    bar.replaceChildren();
    legend.replaceChildren();
    const hasMeals = summary.mealCount > 0;
    const shares = calorieShares(summary);
    bar.setAttribute('aria-label', shares.map(({macro, share}) => `${macro.label} ${share} %`).join(', '));

    for (const {macro, share} of shares) {
        const segment = element('div', macro.className);
        segment.style.width = `${share}%`;
        bar.append(segment);

        const [min, max] = macro.referencePercent;
        const direction = share < min ? '↓' : share > max ? '↑' : '';
        const value = element('strong', hasMeals && direction ? 'off' : null, hasMeals ? `${share} % ${direction}`.trim() : '—');
        if (hasMeals && direction) value.title = direction === '↑' ? 'Au-dessus du repère' : 'En dessous du repère';
        const item = element('li');
        item.append(
            element('span', `dot ${macro.className}`),
            element('span', null, macro.label),
            value,
            element('span', 'muted reference', `repère ${min}–${max} %`));
        legend.append(item);
    }
}

function renderFavoriteDish(favorite) {
    $('favorite-dish').textContent = favorite ? favorite.name : '—';
    $('favorite-detail').textContent = favorite
        ? `${favorite.count} fois en ${SUMMARY_DAYS} jours`
        : 'Aucun plat mangé deux fois pour l\'instant';
}


async function loadPreferences() {
    const preferences = await api('/api/preferences');
    state.goal = preferences.dailyKilocalorieGoal;
    $('goal-form').elements.goal.value = state.goal ?? '';
}

function setUpGoal() {
    $('goal-form').addEventListener('submit', (event) => {
        event.preventDefault();
        const input = event.target.elements.goal.value;
        whileBusy(event.target.querySelector('button'), 'Enregistrement…', async () => {
            const preferences = await sendJson('PUT', '/api/preferences',
                {dailyKilocalorieGoal: input === '' ? null : Number(input)});
            state.goal = preferences.dailyKilocalorieGoal;
            await Promise.all([loadStats(), loadSummary()]);
            toast(state.goal ? 'Objectif enregistré pour ce navigateur.' : 'Objectif retiré.');
        });
    });
}


async function refreshLists() {
    await Promise.all([loadHistory(true), loadStats(), loadSummary()]);
}

setUpUpload();
setUpMealActions();
setUpHistory();
setUpStats();
setUpGoal();
window.addEventListener('hashchange', openMealFromHash);
// The goal is drawn on the summary and the chart, so it has to be known before they render.
loadPreferences()
    .catch((error) => toast(error.message, true))
    .then(refreshLists)
    .catch((error) => toast(error.message, true));
openMealFromHash();
