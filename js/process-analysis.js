/* 成形・検査分析の読取専用操作。集計値を変更せず、絞り込み・並べ替え・元実績確認を行う。 */
(function () {
    'use strict';
    const body = document.getElementById('processRows');
    const controls = document.getElementById('processControls');
    if (!body || !controls) return; // DBエラー・対象月の実績なしでは一覧操作を行わない。

    const part = document.getElementById('processPart');
    const worker = document.getElementById('processWorker');
    const state = document.getElementById('processState');
    const sort = document.getElementById('processSort');
    const groups = Array.from(body.querySelectorAll('tr[data-process-row]')).map(function (row, index) {
        return { row: row, index: index, detail: null, loaded: false, loading: false };
    });

    // 候補は対象月の実績から取得する。業務キーは加工せず、画面表示にだけ未設定の注記を使う。
    [[part, 'part'], [worker, 'worker']].forEach(function (entry) {
        const values = Array.from(new Set(groups.map(function (g) { return g.row.dataset[entry[1]]; })));
        values.sort(function (a, b) { return a.localeCompare(b, 'ja'); });
        values.forEach(function (value, index) {
            const option = new Option(value || '（未設定）', String(index + 1));
            option.dataset.key = value;
            entry[0].add(option);
        });
    });

    /** 数量0と実績なしを区別する。算出不能な率は常に並べ替えの最後へ置く。 */
    function score(group, key) {
        const d = group.row.dataset;
        const hasMolding = d.state !== 'inspection';
        const hasInspection = d.state !== 'molding';
        const mt = Number(d.moldingTotal), it = Number(d.inspectionTotal);
        const md = Number(d.moldingDefects), id = Number(d.inspectionDefects);
        if (key === 'moldingDefects') return hasMolding ? md : null;
        if (key === 'inspectionDefects') return hasInspection ? id : null;
        if (key === 'moldingRate') return hasMolding && mt > 0 ? md / mt : null;
        if (key === 'inspectionRate') return hasInspection && it > 0 ? id / it : null;
        if (key === 'combinedRate') return hasMolding && hasInspection && mt > 0 ? (md + id) / mt : null;
        return null;
    }

    function matches(select, value) {
        return !select.value || select.options[select.selectedIndex].dataset.key === value;
    }

    /** すべての選択条件を満たす行だけ表示し、状態件数も表示中の行から数える。 */
    function refresh() {
        const counts = { both: 0, molding: 0, inspection: 0 };
        const ordered = groups.slice().sort(function (a, b) {
            if (sort.value === 'original') return a.index - b.index;
            const av = score(a, sort.value), bv = score(b, sort.value);
            if (av === null && bv !== null) return 1;
            if (av !== null && bv === null) return -1;
            return (av === null ? 0 : bv - av) || a.index - b.index;
        });
        ordered.forEach(function (g) {
            const d = g.row.dataset;
            const show = matches(part, d.part) && matches(worker, d.worker) && (!state.value || state.value === d.state);
            g.row.hidden = !show;
            if (show) counts[d.state]++;
            body.appendChild(g.row);
            if (g.detail) {
                g.detail.hidden = !show || g.row.querySelector('button').getAttribute('aria-expanded') !== 'true';
                body.appendChild(g.detail);
            }
        });
        const total = counts.both + counts.molding + counts.inspection;
        document.getElementById('processCounts').textContent = '表示 ' + total + ' / ' + groups.length
            + '件　｜　両工程実績あり ' + counts.both + '件　｜　検査実績未確認 ' + counts.molding
            + '件　｜　成形実績未確認 ' + counts.inspection + '件';
        document.getElementById('processEmpty').hidden = total !== 0;
        window.dispatchEvent(new Event('resize'));
    }

    /** JSONをtextContentで描画し、品番や作業内容をHTMLとして実行させない。 */
    function renderDetails(cell, items, group) {
        cell.replaceChildren();
        const title = document.createElement('p');
        title.className = 'process-detail-title';
        title.textContent = group.row.dataset.date + ' / ' + group.row.dataset.part + ' / '
            + (group.row.dataset.worker || '作業者未設定') + '　元実績 ' + items.length + '件（読取専用）';
        cell.appendChild(title);
        if (!items.length) {
            cell.appendChild(document.createTextNode('対象の元実績がありません。画面を再表示してください。'));
            return;
        }
        const table = document.createElement('table');
        table.className = 'process-detail-table';
        const header = table.createTHead().insertRow();
        ['工程', '日報ID', '明細ID', '作業実績日', '作業内容', '機械番号', '勤務区分', '良品数', '不良数'].forEach(function (label) {
            const th = document.createElement('th');
            th.scope = 'col'; th.textContent = label; header.appendChild(th);
        });
        const detailBody = table.createTBody();
        items.forEach(function (item) {
            const row = detailBody.insertRow();
            [item.stage, item.reportId, item.recordId, item.workDate, item.work, item.machine, item.shift, item.good, item.defects]
                .forEach(function (value) { row.insertCell().textContent = value == null || value === '' ? '-' : String(value); });
        });
        cell.appendChild(table);
        const note = document.createElement('p');
        note.textContent = '照合は成形日基準です。仕上げの作業実績日が翌月でも対象に含みます。各工程の内訳合計は一覧の数量に対応します。';
        cell.appendChild(note);
    }

    groups.forEach(function (group) {
        const button = group.row.querySelector('.process-detail-button');
        const detailId = 'processDetail' + group.index;
        button.setAttribute('aria-controls', detailId);
        button.addEventListener('click', function () {
            const expanded = button.getAttribute('aria-expanded') === 'true';
            button.setAttribute('aria-expanded', String(!expanded));
            button.textContent = expanded ? '内訳を見る' : '内訳を閉じる';
            if (!group.detail) {
                group.detail = document.createElement('tr');
                group.detail.className = 'process-detail-row'; group.detail.id = detailId;
                const cell = group.detail.insertCell(); cell.colSpan = 12;
                cell.setAttribute('role', 'status'); cell.setAttribute('aria-live', 'polite');
                group.row.after(group.detail);
            }
            group.detail.hidden = expanded;
            if (expanded || group.loaded || group.loading) return;
            const cell = group.detail.cells[0];
            cell.textContent = '内訳を取得しています…';
            group.loading = true;
            const d = group.row.dataset;
            const query = new URLSearchParams({ view: 'process', month: body.dataset.month, detail: '1',
                date: d.date, part: d.part, worker: d.worker, state: d.state });
            // Eclipseの既存JavaScript検証に合わせ、async/awaitではなく既存画面と同じPromise形式を使う。
            // 成功・失敗のどちらでもloadingを解除し、通信失敗後に再取得できるようにする。
            return fetch(body.dataset.endpoint + '?' + query, { credentials: 'same-origin', cache: 'no-store' })
                .then(function (response) {
                    if (response.status === 403) throw new Error('ログイン状態を確認してから再表示してください。');
                    if (response.status === 404) throw new Error('対象の実績が変わりました。画面を再表示してください。');
                    if (!response.ok) throw new Error('内訳を取得できませんでした。閉じてから再度開いてください。');
                    return response.json();
                })
                .then(function (items) {
                    if (!Array.isArray(items)) throw new Error('内訳を確認できません。画面を再表示してください。');
                    renderDetails(cell, items, group);
                    group.loaded = true;
                })
                .catch(function (error) {
                    cell.textContent = error instanceof TypeError
                        ? '通信に失敗しました。閉じてから再度開いてください。' : error.message;
                })
                .then(function () {
                    group.loading = false;
                });
        });
    });
    controls.addEventListener('change', refresh);
    document.getElementById('processReset').addEventListener('click', function () {
        part.value = ''; worker.value = ''; state.value = ''; sort.value = 'original'; refresh();
    });
    refresh();
}());
