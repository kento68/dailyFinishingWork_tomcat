/* Analysis専用の表示補助。日本語固定で、画面サイズに応じた表領域の調整だけを行う。 */
(function () {
    'use strict';
    // ヘッダーの折返しや端末の回転でも、表領域が固定フッターへ重ならない高さにする。
    function fitTable() {
        const header = document.querySelector('header');
        document.body.style.marginTop = (header.offsetHeight + 12) + 'px';
        const table = document.querySelector('.analysis-table-wrap');
        // エラー・実績なし画面には表がないため、ヘッダー余白の調整だけで終了する。
        if (!table) {
            return;
        }
        // 仕上げ実績分析はdailyMoldingWorkGと同じCSSの最大高さを使用する。
        // 上部のタブや説明文の高さを引くと参照元より短くなるため、ここでは縮めない。
        if (table.closest('.finishing-analysis-page')) {
            table.style.removeProperty('height');
            return;
        }
        const footer = document.querySelector('footer');
        // 工程比較表は残りの表示領域に収め、狭い画面でも最低120pxの操作領域を確保する。
        table.style.height = Math.max(120, window.innerHeight - table.getBoundingClientRect().top
                - footer.offsetHeight - 16) + 'px';
    }
    // ウィンドウのサイズ変更や端末回転後にも、現在の配置から表の高さを再計算する。
    window.addEventListener('resize', fitTable);
    // 集計条件の開閉後も表の高さを再計算し、固定フッターへの重なりを防ぐ。
    document.querySelectorAll('.process-conditions').forEach(function (details) {
        details.addEventListener('toggle', fitTable);
    });
    // deferでDOM構築後に読み込まれるため、初回表示時にもサイズ調整を実行する。
    // DOMの実績値を候補に使い、文字列をHTMLとして組み立てず安全に表示する。
    const filters = document.getElementById('analysisFilters');
    if (filters) {
        const selects = Array.from(filters.querySelectorAll('select'));
        const groups = Array.from(document.querySelectorAll('tbody[data-part]'));
        const keys = ['part', 'worker', 'work', 'shift'];
        selects.forEach(function (select, index) {
            const values = Array.from(new Set(groups.map(function (group) { return group.dataset[keys[index]]; })));
            // 品番はサーバー側の安定ソート済み順を使い、表と候補の並びを一致させる。
            values.forEach(function (value) {
                if (value) select.add(new Option(value, value));
            });
        });
        filters.addEventListener('change', function () {
            let visible = 0;
            groups.forEach(function (group) {
                group.hidden = !selects.every(function (select, index) {
                    return !select.value || select.value === group.dataset[keys[index]];
                });
                if (!group.hidden) visible++;
            });
            document.getElementById('analysisSearchEmpty').hidden = visible > 0 || groups.length === 0;
            fitTable();
        });
    }
    fitTable();
}());
