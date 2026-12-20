<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="java.util.*,model.ProcessDefectRow" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%--
    成形・検査実績分析画面。
    Analysis Servletから受け取った月別の工程実績と照合結果を表示する。
--%>
<%!
    /** DB文字列は表示時にエスケープし、作業者名・品番をHTMLとして解釈させない。 */
    private String h(String s) {
        return s == null ? "" : s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
%>

<%
    // Analysis Servletが設定した表示月・工程別集計結果を受け取る。
    String context = request.getContextPath();
    String month = (String) request.getAttribute("targetMonth");
    List<ProcessDefectRow> rows =
            (List<ProcessDefectRow>) request.getAttribute("processRows");
    String[] ja = {
            "成形日", "品番", "成形作業者", "成形総数", "成形不良数", "成形のみ (%)",
            "対象工程の延べ数量", "対象工程の不良数", "対象工程の不良率 (%)", "合算不良率・参考 (%)", "実績状態", "元実績"
    };
%>

<!DOCTYPE html>
<html lang="ja">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>成形・検査実績分析 - DailyFinishingWork</title>
    <link rel="stylesheet" href="<%= context %>/css/app-common.css?v=20261106_process_layout">
    <script src="<%= context %>/js/analysis.js?v=20261106_process" defer></script>
    <script src="<%= context %>/js/process-analysis.js?v=20261106_process_fix1" defer></script>
</head>
<body class="analysis-body">

<header>
    <ul>
        <li class="contact"><c:out value="${loginUser.name}"/>:ﾛｸﾞｲﾝ中</li>
    </ul>
</header>

<main class="analysis-page process-page">
    <h1 class="list-page-title">成形・検査実績分析</h1>

    <%-- 分析画面切替：表示月を引き継いで仕上げ実績／成形・検査実績を表示する。 --%>
    <nav class="analysis-tabs" aria-label="Analysis">
        <a href="<%= context %>/Analysis?month=<%= month %>">仕上げ実績分析</a>
        <a aria-current="page"
           href="<%= context %>/Analysis?view=process&amp;month=<%= month %>">成形・検査実績分析</a>
    </nav>

    <%-- GETのviewを保持し、表示月変更後も工程比較画面へ戻す。 --%>
    <form class="analysis-toolbar" method="get" action="<%= context %>/Analysis">
        <input type="hidden" name="view" value="process">
        <a class="analysis-button" aria-label="前月"
           href="<%= context %>/Analysis?view=process&amp;month=<%= request.getAttribute("previousMonth") %>">&#9664;</a>
        <label for="processMonth">表示月</label>
        <input id="processMonth" type="month" name="month"
               min="1001-01" max="9998-12" value="<%= month %>" required>
        <button class="analysis-button">表示</button>
        <a class="analysis-button" aria-label="翌月"
           href="<%= context %>/Analysis?view=process&amp;month=<%= request.getAttribute("nextMonth") %>">&#9654;</a>
        <%-- 仕上げ側と同じ選択年月表示。集計基準は引き続き成形日を使用する。 --%>
        <strong><%= request.getAttribute("targetMonthLabel") %></strong>
    <%-- 月次実績と同じ帯の右側へ条件を配置する。状態件数は現在の表示条件に追従する。 --%>
    <div class="process-controls" id="processControls">
        <label for="processPart">品番<select id="processPart"><option value="">すべて</option></select></label>
        <label for="processWorker">成形作業者<select id="processWorker"><option value="">すべて</option></select></label>
        <label for="processState">実績状態<select id="processState">
            <option value="">すべて</option><option value="both">両工程実績あり</option>
            <option value="molding">検査実績未確認</option><option value="inspection">成形実績未確認</option>
        </select></label>
        <label for="processSort">並べ替え<select id="processSort">
            <option value="original">成形日が新しい順</option>
            <option value="moldingDefects">成形不良数が多い順</option>
            <option value="moldingRate">成形不良率が高い順</option>
            <option value="inspectionDefects">対象工程の不良数が多い順</option>
            <option value="inspectionRate">対象工程の不良率が高い順</option>
            <option value="combinedRate">合算不良率が高い順（参考）</option>
        </select></label>
        <button type="button" class="analysis-button" id="processReset">条件を解除</button>
    </div>
    </form>

    <%-- 詳細条件は必要なときに開く。常時表示の説明でタブレットの表領域を圧迫しない。 --%>
    <details class="process-conditions">
        <summary>集計条件・計算方法</summary>
        <p>成形：全登録実績 ／ 仕上げ：承認済みのA・B・C・B＋C・D（'C除外）。品番・成形日・成形作業者で照合。</p>
        <p class="analysis-source">対象工程の延べ数量には磨き・バリ取りなどを含み、実品数とは一致しません。合算不良率（参考）は両工程の不良数合計÷成形総数です。数量差から未検査数は算出しません。</p>
        <p>「両工程実績あり」は照合キーの一致を示し、数量一致や検査完了を保証しません。「検査実績未確認」は対象工程の承認済み実績がない状態です。未承認・対象外工程の実績は含みません。</p>
    </details>

    <%-- DB取得エラーと対象月の実績なしを区別し、取得成功時のみ一覧を表示する。 --%>
    <% if (Boolean.TRUE.equals(request.getAttribute("processError"))) { %>
        <p class="analysis-error" role="alert">工程データを取得できません。成形DBの接続・参照権限を確認してください。</p>
    <% } else if (rows.isEmpty()) { %>
        <p>対象月の実績はありません。</p>
    <% } else { %>
        <p id="processCounts" class="process-counts" role="status" aria-live="polite"></p>
        <p id="processEmpty" hidden>条件に一致する実績はありません。</p>
        <div class="analysis-table-wrap" tabindex="0" role="region" aria-label="工程別不良率">
            <table class="analysis-table process-defect-table">
                <thead>
                    <tr>
                        <% for (int i = 0; i < ja.length; i++) { %>
                            <th><%= ja[i] %></th>
                        <% } %>
                    </tr>
                </thead>
                <tbody id="processRows" data-endpoint="<%= context %>/Analysis" data-month="<%= h(month) %>">
                    <%
                        for (ProcessDefectRow r : rows) {
                            // 工程ごとの総数を分母とし、工程実績がない場合は数量0と区別する。
                            long mt = r.moldingGood + r.moldingDefects, it = r.inspectionGood + r.inspectionDefects;
                            String status = r.getStatusLabel();
                    %>
                        <tr data-process-row data-part="<%= h(r.part) %>" data-worker="<%= h(r.worker) %>"
                            data-date="<%= r.date %>" data-state="<%= r.getStatusKey() %>"
                            data-molding-total="<%= mt %>" data-inspection-total="<%= it %>"
                            data-molding-defects="<%= r.moldingDefects %>" data-inspection-defects="<%= r.inspectionDefects %>">
                            <td><%= r.date %></td>
                            <td><%= h(r.part) %></td>
                            <td><%= h(r.worker) %></td>
                            <td><%= r.moldingPresent ? Long.toString(mt) : "-" %></td>
                            <td><%= r.moldingPresent ? Long.toString(r.moldingDefects) : "-" %></td>
                            <td><%= r.moldingPresent ? ProcessDefectRow.rate(r.moldingDefects, mt) : "-" %></td>
                            <td><%= r.inspectionPresent ? Long.toString(it) : "-" %></td>
                            <td><%= r.inspectionPresent ? Long.toString(r.inspectionDefects) : "-" %></td>
                            <td><%= r.inspectionPresent ? ProcessDefectRow.rate(r.inspectionDefects, it) : "-" %></td>
                            <td><%= r.moldingPresent && r.inspectionPresent
                                    ? ProcessDefectRow.rate(r.moldingDefects + r.inspectionDefects, mt) : "-" %></td>
                            <td>
                                <span class="process-status <%= !r.moldingPresent ? "is-unmatched"
                                        : !r.inspectionPresent ? "is-pending" : "is-matched" %>"><%= status %></span>
                            </td>
                            <td><button type="button" class="process-detail-button" aria-expanded="false">内訳を見る</button></td>
                        </tr>
                    <% } %>
                </tbody>
            </table>
        </div>
    <% } %>
</main>

<footer>
    <ul>
        <li><a href="<%= context %>/BaseWorkGList">戻る</a></li>
    </ul>
</footer>

</body>
</html>
