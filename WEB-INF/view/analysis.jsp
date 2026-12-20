<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
    import="model.*,java.util.*,java.time.*,java.math.*" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%--
    仕上げ実績分析画面。Analysis Servletが検証・取得した年月、日別実績、基準値を表示する。
    数量・率・工数の計算はAnalysisRowへ委ね、このJSPでは表示形式と強調色を決定する。
--%>
<%!
    /** DB由来の品名・担当者名をHTMLや属性へ安全に表示する。業務キー自体は変更しない。 */
    private String h(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    /** 空の基準値は0でなく未設定と表示する。 */
    private String standard(String value) {
        return value == null || value.isEmpty()
                ? "<span class=\"analysis-missing\">未設定</span>" : h(value);
    }

    /** 実績なしはハイフン。day=0は月・年合計、率と分/本はModelの合計値ベースの計算を使う。 */
    private String value(AnalysisRow row, int metric, int day) {
        // 未登録日は0と区別する。月・年合計(day=0)は日別の存在判定を通さず集計値を表示する。
        if (day != 0 && !row.hasData(day)) {
            return "-";
        }
        // metricの順序は下のmetricsJaと対応する。数量は桁区切り、時間は小数2桁で表示する。
        if (metric == 0) {
            return String.format(Locale.ROOT, "%,d", row.getFinished(day));
        }
        if (metric == 1) {
            return String.format(Locale.ROOT, "%,d", row.getGood(day));
        }
        if (metric == 2) {
            return String.format(Locale.ROOT, "%,d", row.getDefects(day));
        }
        if (metric == 4) {
            return row.getHours(day).setScale(2, RoundingMode.HALF_UP).toPlainString();
        }
        // 仕上げ数0では不良率・分/本を算出できないため、Modelの0をそのまま表示しない。
        if (row.getFinished(day) == 0) {
            return "-";
        }
        return metric == 3 ? row.getDefectRate(day).toPlainString() + "%"
                : row.getMinutesPerPiece(day).toPlainString();
    }

    /** 土日色は列の全セル、当日は左右線も適用する。 */
    private String dayClass(YearMonth month, int day) {
        LocalDate date = month.atDay(day);
        String cls = date.getDayOfWeek() == DayOfWeek.SATURDAY ? " is-saturday"
                : date.getDayOfWeek() == DayOfWeek.SUNDAY ? " is-sunday" : "";
        return cls + (date.equals(LocalDate.now()) ? " is-today" : "");
    }
%>
<%
    // Servletから日別集計・表示月・Excel由来基準を受け取る。直接JSPアクセスはWEB-INFで拒否される。
    List<AnalysisRow> rows = (List<AnalysisRow>) request.getAttribute("analysisRows");
    Map<String, AnalysisStandard> standards = (Map<String, AnalysisStandard>) request.getAttribute("analysisStandards");
    YearMonth month = YearMonth.parse((String) request.getAttribute("targetMonth"));
    boolean annual = Boolean.TRUE.equals(request.getAttribute("annual"));
    int year = (Integer) request.getAttribute("targetYear");
    int periods = annual ? 12 : month.lengthOfMonth();
    // 安定ソートにより、同一品番内の作業内容・勤務・担当者の既存順を維持する。
    rows = new ArrayList<>(rows);
    rows.sort(Comparator.comparing(AnalysisRow::getPartnumber));
    String context = request.getContextPath();
    // 指標名の配列順はvalue()のmetric判定および6行結合(rowspan)と合わせる。
    String[] metricsJa = {"仕上げ数", "良品数", "不良数", "不良率", "時間 (h)", "分/本"};
    String[] daysJa = {"月", "火", "水", "木", "金", "土", "日"};
%>
<!DOCTYPE html>
<html lang="ja">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>作業実績分析 - DailyFinishingWork</title>
    <link rel="stylesheet" href="<%= context %>/css/app-common.css?v=20261106_annual">
    <script src="<%= context %>/js/analysis.js?v=20261106_annual" defer></script>
</head>
<body class="analysis-body">
<header>
    <ul>
        <%-- 他ページへのメニューは設けず、既存一覧と同じログイン表示だけを置く。 --%>
        <li class="contact"><c:out value="${loginUser.name}"/>:ﾛｸﾞｲﾝ中</li>
    </ul>
</header>
<main class="analysis-page finishing-analysis-page">
    <h1 class="list-page-title">作業実績分析</h1>
    <nav class="analysis-tabs" aria-label="Analysis">
        <a <%= annual ? "" : "aria-current=\"page\"" %> href="<%= context %>/Analysis?month=<%= month %>">月次実績</a>
        <a <%= annual ? "aria-current=\"page\"" : "" %> href="<%= context %>/Analysis?view=annual&amp;year=<%= year %>&amp;month=<%= month %>">年間実績</a>
        <a href="<%= context %>/Analysis?view=process&amp;month=<%= month %>">成形・検査実績分析</a>
    </nav>
    <%-- 月はGETで保持し、前後月のURLもServletで検証済みの年月だけを使う。 --%>
    <form class="analysis-toolbar" action="<%= context %>/Analysis" method="get">
        <% if (annual) { %>
        <input type="hidden" name="view" value="annual">
        <input type="hidden" name="month" value="<%= month %>">
        <label for="analysisYear">表示年</label>
        <input type="number" id="analysisYear" name="year" min="1001" max="9998" required value="<%= year %>">
        <button type="submit" class="analysis-button">表示</button>
        <strong><%= year %>年</strong>
        <% } else { %>
        <a class="analysis-button" href="<%= context %>/Analysis?month=<%= request.getAttribute("previousMonth") %>"
           title="前月" aria-label="前月">&#9664;</a>
        <label for="analysisMonth">表示月</label>
        <input type="month" id="analysisMonth" name="month" min="1001-01" max="9998-12" required value="<%= month %>">
        <button type="submit" class="analysis-button">表示</button>
        <a class="analysis-button" href="<%= context %>/Analysis?month=<%= request.getAttribute("nextMonth") %>"
           title="翌月" aria-label="翌月">&#9654;</a>
        <strong><%= month.getYear() %>年<%= month.getMonthValue() %>月</strong>
        <% } %>
        <%-- 候補は表示中の承認済み実績から作成し、4項目をAND条件で絞り込む。 --%>
        <div class="analysis-filters" id="analysisFilters">
            <% String[] filterLabels = {"品番", "担当者", "作業内容", "勤務区分"};
               for (int i = 0; i < filterLabels.length; i++) { %>
            <label for="analysisFilter<%= i %>"><%= filterLabels[i] %>
                <select id="analysisFilter<%= i %>" data-column="<%= i %>"><option value="">すべて</option></select>
            </label>
            <% } %>
        </div>
    </form>
    <p id="analysisSearchEmpty" role="status" hidden>条件に一致する承認済み仕上げ実績はありません。</p>
    <p class="analysis-source">原価・目標・1時間当たり：添付実績表 2611の基準（分/本・本/h）</p>
    <%-- 取得エラーを「実績なし」と混同せず、正常取得時だけ日別実績表を描画する。 --%>
    <% if (Boolean.TRUE.equals(request.getAttribute("analysisError"))) { %>
        <p class="analysis-error" role="alert">集計データを取得できませんでした。時間をおいて再度お試しください。</p>
    <% } else if (rows.isEmpty()) { %>
        <p class="analysis-empty">この<%= annual ? "年" : "月" %>の承認済み仕上げ実績はありません。</p>
    <% } else { %>
        <%-- 8つの識別・基準列は左固定、合計は右固定。見出しと数値を同じ1日～月末の順で表示する。 --%>
        <div class="analysis-table-wrap" tabindex="0" role="region" aria-label="<%= annual ? "年間" : "月次" %>仕上げ実績">
            <table class="analysis-table">
                <thead>
                    <tr>
                        <th class="analysis-fixed ac-part">品番・品名</th>
                        <th class="analysis-fixed ac-worker">担当者</th>
                        <th class="analysis-fixed ac-work">作業内容</th>
                        <th class="analysis-fixed ac-shift">勤務区分</th>
                        <th class="analysis-fixed ac-cost">原価<br>分/本</th>
                        <th class="analysis-fixed ac-target">目標<br>分/本</th>
                        <th class="analysis-fixed ac-hourly">1時間当たり<br>本</th>
                        <th class="analysis-fixed ac-metric">指標</th>
                        <%
                            for (int day = 1; day <= periods; day++) {
                                if (annual) { %>
                            <th class="analysis-day"><%= day %>月</th>
                        <%      continue;
                                }
                                int weekday = month.atDay(day).getDayOfWeek().getValue() - 1;
                        %>
                            <th class="analysis-day<%= (annual ? "" : dayClass(month, day)) %>"><span><%= day %></span><br>
                                <span><%= daysJa[weekday] %></span></th>
                        <% } %>
                        <th class="analysis-total"><%= annual ? "年間合計" : "月合計" %></th>
                    </tr>
                </thead>

                <%-- 1つの集計単位をtbodyでまとめ、品番・作業内容・勤務区分・担当者の境界を示す。 --%>
                <%
                    for (AnalysisRow row : rows) {
                        AnalysisStandard std = standards.get(row.getPartnumber());
                %>
                    <tbody data-part="<%= h(row.getPartnumber()) %>" data-worker="<%= h(row.getWorkerName()) %>"
                           data-work="<%= h(row.getWorkdetails()) %>" data-shift="<%= h(row.getWorkinghours()) %>">
                        <% for (int metric = 0; metric < metricsJa.length; metric++) { %>
                            <tr>
                                <%-- 識別情報と基準値は先頭指標行だけ出力し、6指標分の行を結合する。 --%>
                                <% if (metric == 0) { %>
                                    <th rowspan="6" class="analysis-fixed ac-part"><strong><%= h(row.getPartnumber()) %></strong><br><%= h(row.getProductname()) %></th>
                                    <td rowspan="6" class="analysis-fixed ac-worker"><%= h(row.getWorkerName()) %></td>
                                    <td rowspan="6" class="analysis-fixed ac-work"><%= h(row.getWorkdetails()) %></td>
                                    <td rowspan="6" class="analysis-fixed ac-shift"><%= h(row.getWorkinghours()) %></td>
                                    <td rowspan="6" class="analysis-fixed ac-cost"><%= standard(std == null ? null : std.getCost()) %></td>
                                    <td rowspan="6" class="analysis-fixed ac-target"><%= standard(std == null ? null : std.getTarget()) %></td>
                                    <td rowspan="6" class="analysis-fixed ac-hourly"><%= standard(std == null ? null : std.getHourly()) %></td>
                                <% } %>
                                <th class="analysis-fixed ac-metric"><%= metricsJa[metric] %></th>
                                <%
                                    for (int day = 1; day <= periods; day++) {
                                        String displayed = value(row, metric, day);
                                        // 不良数・不良率のセルだけを強調し、良品数や作業時間と取り違えないようにする。
                                        boolean warn = (metric == 2 || metric == 3) && row.getDefects(day) > 0;
                                %>
                                    <td class="analysis-day<%= (annual ? "" : dayClass(month, day)) %><%= warn ? " analysis-warning" : "" %><%= "-".equals(displayed) ? " analysis-missing" : "" %>"><%= displayed %></td>
                                <% } %>
                                <%-- 累計列はday=0で月合計を取得し、不良率・分/本も合計数量を基に再計算する。 --%>
                                <td class="analysis-total<%= (metric == 2 || metric == 3) && row.getDefects(0) > 0 ? " analysis-warning" : "" %>"><%= value(row, metric, 0) %></td>
                            </tr>
                        <% } %>
                    </tbody>
                <% } %>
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
