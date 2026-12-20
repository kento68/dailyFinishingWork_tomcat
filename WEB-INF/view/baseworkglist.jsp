<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="model.*,java.util.*"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%-- 
    仕上げ日報一覧画面。
    一覧表示、検索、新規作成、更新、削除、承認済み日報のCSV出力を行う。
--%>
<%!
    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }

        return value
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
%>

<%
    /* ==================================================
       1. 仕上げ日報：一覧データ取得
       --------------------------------------------------
       BaseWorkGList Servlet 側で
       request.setAttribute("baseworkinfolist", baseworkinfolist);
       されている一覧データを受け取る。
    ================================================== */
    List<BaseWorkGInfo> baseworkinfolist =
            (List<BaseWorkGInfo>) request.getAttribute("baseworkinfolist");

    if (baseworkinfolist == null) {
        baseworkinfolist = new ArrayList<BaseWorkGInfo>();
    }


    /* ==================================================
       2. 編集対象取得
       --------------------------------------------------
       一覧画面では基本的に使用しないが、
       既存処理との互換性を考えて残している。
    ================================================== */
    BaseWorkGInfo baseworkinfo =
            (BaseWorkGInfo) request.getAttribute("baseworkinfo");

    String id = "";

    if (baseworkinfo != null && baseworkinfo.getId() > 0) {
        id = String.valueOf(baseworkinfo.getId());
    }


    /* ==================================================
       3. BaseWorkGInfo 各項目の値取得
       --------------------------------------------------
       一覧画面では直接使用しない項目もあるが、
       既存画面の処理と合わせて残している。
    ================================================== */
    String flag = baseworkinfo == null ? "" : String.valueOf(baseworkinfo.getFlag());
    String arrangementnumber = baseworkinfo == null ? "" : baseworkinfo.getArrangementnumber();
    String workinghours = baseworkinfo == null ? "" : baseworkinfo.getWorkinghours();
    String status = baseworkinfo == null ? "" : baseworkinfo.getStatus();
    String workperformancedate = baseworkinfo == null ? "" : baseworkinfo.getWorkperformancedate();
    String workmannumber = baseworkinfo == null ? "" : baseworkinfo.getWorkmannumber();
    String approver = baseworkinfo == null ? "" : baseworkinfo.getApprover();
    String wastesorting = baseworkinfo == null ? "" : baseworkinfo.getWastesorting();


    /* ==================================================
       4. メッセージ取得
       --------------------------------------------------
       登録・更新・削除後のメッセージを表示する。
       request と session の両方を見る形にしておく。
    ================================================== */
    String err = (String) request.getAttribute("err");

    if (err == null) {
        err = (String) session.getAttribute("err");
    }

    // DAO取得失敗は「該当データなし」と区別し、Servletからのエラーを既存のエラー欄へ表示する。
    String listError = (String) request.getAttribute("errorMessage");
    if (listError != null) {
        err = listError;
    }

    String msg = (String) request.getAttribute("msg");

    if (msg == null) {
        msg = (String) session.getAttribute("msg");
    }

    session.removeAttribute("err");
    session.removeAttribute("msg");


    /* ==================================================
       5. ログインユーザー取得
       --------------------------------------------------
       ヘッダー表示、CSV・削除ボタンの表示制御に使用する。
    ================================================== */
    User loginUser = (User) session.getAttribute("loginUser");
    boolean isAdmin = loginUser != null && "管理者".equals(loginUser.getAuthority());


    /* ==================================================
       6. 検索キーワード取得
       --------------------------------------------------
       検索後も検索欄に入力値を残すために使用する。
    ================================================== */
    String searchKeyword = (String) request.getAttribute("searchKeyword");

    if (searchKeyword == null) {
        searchKeyword = request.getParameter("searchKeyword");
    }

    if (searchKeyword == null) {
        searchKeyword = "";
    }

    Integer pageSizeValue = (Integer) request.getAttribute("pageSize");
    Integer currentPageValue = (Integer) request.getAttribute("currentPage");
    Integer totalPagesValue = (Integer) request.getAttribute("totalPages");
    Integer totalCountValue = (Integer) request.getAttribute("totalCount");

    int pageSize = pageSizeValue == null ? 25 : pageSizeValue.intValue();
    int currentPage = currentPageValue == null ? 1 : currentPageValue.intValue();
    int totalPages = totalPagesValue == null ? 1 : totalPagesValue.intValue();
    int totalCount = totalCountValue == null ? baseworkinfolist.size() : totalCountValue.intValue();

    String encodedSearchKeyword = java.net.URLEncoder.encode(searchKeyword, "UTF-8");
    String pagingBaseUrl = request.getContextPath()
            + "/BaseWorkGList?searchKeyword=" + encodedSearchKeyword
            + "&pageSize=" + pageSize
            + "&page=";
    int previousPage = currentPage > 1 ? currentPage - 1 : 1;
    int nextPage = currentPage < totalPages ? currentPage + 1 : totalPages;
%>

<!DOCTYPE html>
<html lang="ja">
<head>
<meta charset="UTF-8">

<!-- ==================================================
     画面幅対応
================================================== -->
<meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no">

<!-- ==================================================
     Bootstrap Icons
================================================== -->
<link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">

<!-- ==================================================
     Bootstrap CSS
================================================== -->
<link rel="stylesheet"
      href="https://maxcdn.bootstrapcdn.com/bootstrap/4.0.0-beta/css/bootstrap.min.css"
      integrity="sha384-/Y6pD6FV/Vv2HJnA6t+vslU6fwYXjCFtcEpHbNJ0lyAFsXTsjBbfaDjzALeQsN6M"
      crossorigin="anonymous">

<!-- ==================================================
     一覧画面共通CSS
     --------------------------------------------------
     名前マスタ一覧・製品情報マスタ一覧と同じCSSを使用する。
================================================== -->
<link rel="stylesheet" type="text/css"
      href="${pageContext.request.contextPath}/css/app-common.css?v=20261026_analysis">

<title>DailyFinishingWork</title>
</head>

<body>

<!-- ==================================================
     ヘッダー
================================================== -->
<header>
    <ul> 
        <%-- 個別担当者だけにAnalysisの入口を表示。直接アクセスはAnalysisAccessFilterでも検証する。 --%>
        <% if (loginUser != null && loginUser.isIndividualAccount()) { %>
        <li><a href="<%= request.getContextPath() %>/BaseWorkGList">Log</a></li>
        <li><a href="<%= request.getContextPath() %>/Analysis">Analysis</a></li>
        <% } %>
        <!-- loginUser分岐処理 -->
        <% if (loginUser != null) { %>
        <li class="contact"><c:out value="${loginUser.name}"/>:ﾛｸﾞｲﾝ中</li>
        <% } else { %>
        <li class="contact"><c:out value="localuser"/>:ﾛｸﾞｲﾝ中</li>
        <% } %>
        <li>
            <button type="button" class="btn btn-primary custom-btn" id="toggle-language-btn" onclick="toggleLanguage()">
                <i class="bi bi-translate"></i>
                <span class="translation-label">Dịch văn bản</span>
            </button>
        </li>
    </ul>
</header>

<!-- ==================================================
     メインコンテナ
================================================== -->
<div class="container-fluid list-page-container">

    <!-- ==================================================
         エラーメッセージ表示
    ================================================== -->
    <% if (err != null) { %>
        <div class="alert alert-danger d-flex align-items-start" role="alert">
            <i class="bi bi-info-circle-fill custom-alert-icon"></i>
            <div class="custom-alert-text">
                <%= escapeHtml(err) %>
            </div>
        </div>
    <% } %>


    <!-- ==================================================
         通常メッセージ表示
    ================================================== -->
    <% if (msg != null) { %>
        <div class="alert alert-success d-flex align-items-start" role="alert">
            <i class="bi bi-info-circle-fill custom-alert-icon"></i>
            <div class="custom-alert-text">
                <%= escapeHtml(msg) %>
            </div>
        </div>
    <% } %>


    <!-- ==================================================
         画面タイトル
    ================================================== -->
    <h4 class="list-page-title" id="page_title">
        仕上げ日報一覧
    </h4>


    <!-- ==================================================
         検索エリア
         --------------------------------------------------
         POSTで BaseWorkGList に検索条件を送信する。
         action=searchKeyword で Servlet 側の検索処理に入る想定。
    ================================================== -->
    <div class="search-area">

        <form action="<%= request.getContextPath() %>/BaseWorkGList"
              method="post">

            <input type="hidden" name="action" value="searchKeyword">
            <%-- 検索実行時は1ページ目へ戻し、選択中の表示件数は維持する。 --%>
            <input type="hidden" name="page" value="1">

            <input type="text"
                   id="searchInput"
                   name="searchKeyword"
                   class="form-control search-input"
                   value="<%= escapeHtml(searchKeyword) %>"
                   placeholder="状態・手配番号・日勤夜勤区分・作業日・担当者・承認者・廃棄物分別・品番・品名で検索">

            <label class="page-size-label" id="page_size_label" for="pageSize">表示件数</label>

            <%-- 表示件数を変更して検索しても、Servlet側で同じ件数のページングを使用する。 --%>
            <select id="pageSize"
                    name="pageSize"
                    class="form-control page-size-select"
                    onchange="this.form.submit();">
                <option value="25" <%= pageSize == 25 ? "selected" : "" %>>25件</option>
                <option value="50" <%= pageSize == 50 ? "selected" : "" %>>50件</option>
                <option value="100" <%= pageSize == 100 ? "selected" : "" %>>100件</option>
            </select>

            <span class="pagination-status">
                表示件数 <%= pageSize %>件 / <%= currentPage %> / <%= totalPages %>ページ（全<%= totalCount %>件）
            </span>

            <button type="submit"
                    class="btn btn-primary search-btn">
                <i class="bi bi-search"></i>
                <span id="search_button_label">検索</span>
            </button>

        </form>

    </div>


    <!-- ==================================================
         一覧操作・テーブルフォーム
         --------------------------------------------------
         一覧内のチェックボックス、選択項目CSV、選択削除などは
         この form から BaseWorkGList へ POST 送信する。
    ================================================== -->
    <form action="<%= request.getContextPath() %>/BaseWorkGList"
          method="post">

        <%-- 削除・CSV後も検索条件、ページ番号、表示件数を維持する。 --%>
        <input type="hidden" name="searchKeyword" value="<%= escapeHtml(searchKeyword) %>">
        <input type="hidden" name="page" value="<%= currentPage %>">
        <input type="hidden" name="pageSize" value="<%= pageSize %>">

        <!-- ==================================================
             操作ボタンエリア
             --------------------------------------------------
             名前マスタ一覧・製品情報マスタ一覧と同じ横並び配置。
        ================================================== -->
        <div class="list-button-area">

            <!-- 樹脂Gの区分を渡し、手配番号任意・成形作業者なしのフォームを開く。 -->
            <button type="button"
                    class="btn btn-info list-action-btn"
                    onclick="location.href='<%= request.getContextPath() %>/BaseWorkGForm?workGroup=resin'">
                <i class="bi bi-plus-circle"></i>
                <span id="new_resin_button_label">新規作成/樹脂G</span>
            </button>

            <!-- 既存の新規作成ボタンはゴムGの表示名に変更し、遷移先を維持する。 -->
            <button type="button"
                    class="btn btn-info list-action-btn"
                    onclick="location.href='<%= request.getContextPath() %>/BaseWorkGForm'">
                <i class="bi bi-plus-circle"></i>
                <span id="new_button_label">新規作成/ゴムG</span>
            </button>

            <!-- 一覧更新 -->
            <button type="button"
                    class="btn btn-secondary list-action-btn"
                    onclick="location.href='<%= request.getContextPath() %>/BaseWorkGList'">
                <i class="bi bi-arrow-clockwise"></i>
                <span id="refresh_button_label">一覧更新</span>
            </button>

            <!-- 製品情報マスタ -->
            <% if (isAdmin) { %>
                <button type="button"
                        class="btn btn-primary list-action-btn"
                        onclick="location.href='<%= request.getContextPath() %>/BaseWorkList'">
                    <i class="bi bi-list-ul"></i>
                    <span id="product_master_button_label">製品情報ﾏｽﾀ</span>
                </button>
            <% } %>

            <!-- 選択項目CSV -->
            <% if (isAdmin) { %>
                <button type="submit"
                        name="action"
                        value="downloadSelected"
                        class="btn btn-success list-action-btn"
                        onclick="return confirmAndDisableSelected();">
                    <i class="bi bi-filetype-csv"></i>
                    <span id="selected_csv_button_label">選択項目 CSV</span>
                </button>
            <% } %>

            <!-- 選択項目削除 -->
            <% if (isAdmin) { %>
                <button type="submit"
                        name="action"
                        value="deleteSelected"
                        class="btn btn-danger list-action-btn"
                        onclick="return confirmSelectedDelete();">
                    <i class="bi bi-trash"></i>
                    <span id="selected_delete_button_label">選択項目 削除</span>
                </button>
            <% } %>

        </div>


        <!-- ==================================================
             一覧テーブル
        ================================================== -->
        <% if (baseworkinfolist != null && !baseworkinfolist.isEmpty()) { %>

            <div class="list-table-wrap">

                <table class="table table-bordered list-table">

                    <thead>
                        <tr>
                            <!-- 全選択チェック -->
                            <th class="check-cell">
                                <input type="checkbox"
                                       id="selectAll"
                                       onclick="toggleSelectAll(this)">
                            </th>

                            <th style="width: 90px;" id="status_header">状態</th>
                            <th style="width: 130px;" id="arrangementnumber_header">手配番号</th>
                            <th style="width: 120px;" id="workinghours_header">日勤夜勤区分</th>
                            <th style="width: 130px;" id="workperformancedate_header">作業実績日</th>
                            <th style="width: 150px;" id="workmannumber_header">作業担当者</th>
                            <th style="width: 150px;" id="approver_header">承認者</th>
                            <th style="width: 150px;" id="wastesorting_header">廃棄物分別</th>
                            <th class="operation-cell" id="operation_header">操作項目</th>
                        </tr>
                    </thead>

                    <tbody>

                        <%
                            /* ==================================================
                               BaseWorkGInfo 一覧表示
                            ================================================== */
                            for (BaseWorkGInfo b : baseworkinfolist) {
                        %>

                            <tr>

                                <!-- ==================================================
                                     チェックボックス
                                     --------------------------------------------------
                                     選択項目CSV・選択項目削除で使用する。
                                ================================================== -->
                                <td class="select-cell">
                                    <input type="checkbox"
                                           name="selectedIds"
                                           value="<%= b.getId() %>"
                                           data-status="<%= escapeHtml(b.getStatus()) %>">
                                </td>


                                <!-- ==================================================
                                     flag hidden
                                     --------------------------------------------------
                                     選択項目CSVなどで flag が必要な場合に使用する。
                                ================================================== -->
                                <td style="display: none;">
                                    <input type="hidden"
                                           name="flag_<%= b.getId() %>"
                                           value="<%= b.getFlag() %>">
                                </td>


                                <!-- ==================================================
                                     状態
                                     --------------------------------------------------
                                     承認：緑
                                     承認以外：赤
                                ================================================== -->
                                <td style="color: <%= "承認".equals(b.getStatus()) ? "green" : "red" %>; font-weight: bold;">
                                    <%= escapeHtml(b.getStatus()) %>
                                </td>

                                <td><%= escapeHtml(b.getArrangementnumber()) %></td>
                                <td><%= escapeHtml(b.getWorkinghours()) %></td>


                                <!-- ==================================================
                                     基本情報
                                ================================================== -->
                                <td><%= escapeHtml(b.getWorkperformancedate()) %></td>
                                <td><%= escapeHtml(b.getWorkmannumber()) %></td>
                                <td><%= escapeHtml(b.getApprover()) %></td>
                                <td><%= escapeHtml(b.getWastesorting()) %></td>


                                <!-- ==================================================
                                     操作項目
                                ================================================== -->
                                <td class="operation-cell">

                                    <!-- ==================================================
                                         更新
                                         --------------------------------------------------
                                         操作列が空欄にならないよう、更新ボタンはflagに関係なく表示する。
                                         目的：一時保存や既存移行データ(flag未設定)でも日報を開いて確認・修正できるようにする。
                                    ================================================== -->
                                    <a href="<%= request.getContextPath() %>/BaseWorkGForm?action=update&id=<%= b.getId() %>"
                                       class="btn btn-primary btn-sm">
                                        <i class="bi bi-pencil-square"></i>
                                        <span class="translate-text" data-ja="更新" data-vi="Cập nhật">更新</span>
                                    </a>

                                    <!-- ==================================================
                                         削除
                                         --------------------------------------------------
                                         削除は管理者のみ許可する。
                                         注意点：flag未設定の既存データでも操作列に削除ボタンを表示する。
                                    ================================================== -->
                                    <% if (isAdmin) { %>
                                        <button type="submit"
                                                name="action"
                                                value="delete"
                                                class="btn btn-danger btn-sm"
                                                onclick="document.getElementById('deleteId').value='<%= b.getId() %>'; return confirmSingleDelete();">
                                            <i class="bi bi-trash"></i>
                                            <span class="translate-text" data-ja="削除" data-vi="Xóa">削除</span>
                                        </button>
                                    <% } %>


                                    <!-- ==================================================
                                         CSVダウンロード
                                         --------------------------------------------------
                                         承認以外は JavaScript 側で無効化する。
                                    ================================================== -->
                                    <% if (isAdmin) { %>

                                        <a href="<%= request.getContextPath() %>/BaseWorkGList?action=download&id=<%= b.getId() %>&searchKeyword=<%= encodedSearchKeyword %>&page=<%= currentPage %>&pageSize=<%= pageSize %>"
                                           id="downloadBtn_<%= b.getId() %>"
                                           class="btn btn-success btn-sm"
                                           data-status="<%= escapeHtml(b.getStatus()) %>"
                                           onclick="return confirmDownload('ダウンロードしてよろしいですか？', '<%= b.getId() %>');">
                                            <i class="bi bi-filetype-csv"></i>
                                            <span class="translate-text" data-ja="CSV" data-vi="CSV">CSV</span>
                                        </a>

                                    <% } %>

                                </td>

                            </tr>

                        <%
                            }
                        %>

                    </tbody>

                </table>

            </div>

        <% } else if (listError == null) { %>

            <!-- ==================================================
                 データなし表示：取得成功時に0件だった場合のみ表示する
            ================================================== -->
            <div class="no-data-message" id="no_data_message">
                表示する仕上げ日報がありません。
            </div>

        <% } %>

        <!-- ==================================================
             ページング表示
             --------------------------------------------------
             dailyMoldingWork と同じく、一覧下部に前後移動ボタンとページ状態を表示する。
        ================================================== -->
        <div class="pagination-area">
            <% if (currentPage > 1) { %>
                <a class="btn btn-secondary pagination-btn"
                   href="<%= pagingBaseUrl + previousPage %>">◀</a>
            <% } else { %>
                <button type="button" class="btn btn-secondary pagination-btn" disabled>◀</button>
            <% } %>

            <span class="pagination-status">
                表示件数 <%= pageSize %>件 / <%= currentPage %> / <%= totalPages %>ページ（全<%= totalCount %>件）
            </span>

            <% if (currentPage < totalPages) { %>
                <a class="btn btn-secondary pagination-btn"
                   href="<%= pagingBaseUrl + nextPage %>">▶</a>
            <% } else { %>
                <button type="button" class="btn btn-secondary pagination-btn" disabled>▶</button>
            <% } %>
        </div>


        <!-- ==================================================
             単体削除用 hidden
             --------------------------------------------------
             行内の削除ボタンを押した時に、JavaScriptでIDをセットする。
        ================================================== -->
        <input type="hidden" id="deleteId" name="id" value="">

    </form>

</div>


<!-- ==================================================
     フッター
================================================== -->
<footer>
    <ul class="d-flex justify-content-between align-items-center">
        <li>
            <a href="<%= request.getContextPath() %>/Logout">
                <span id="logout_label">Logout</span>
            </a>
        </li>
    </ul>
</footer>


<script>
/* ==================================================
   翻訳機能：日本語 / ベトナム語切替
   --------------------------------------------------
   dailyMoldingWork と同じく、画面内の表示文字をボタンで切り替える。
   DB登録値、検索値、CSV判定用data-statusは変更しない。
================================================== */
let currentLanguage = "ja";

const translationMap = {
    page_title: { ja: "仕上げ日報一覧", vi: "Danh sách báo cáo hoàn thiện" },
    search_button_label: { ja: "検索", vi: "Tìm kiếm" },
    page_size_label: { ja: "表示件数", vi: "Số dòng hiển thị" },
    new_resin_button_label: { ja: "新規作成/樹脂G", vi: "Tạo mới/Nhóm nhựa" },
    new_button_label: { ja: "新規作成/ゴムG", vi: "Tạo mới/Nhóm cao su" },
    refresh_button_label: { ja: "一覧更新", vi: "Cập nhật danh sách" },
    product_master_button_label: { ja: "製品情報ﾏｽﾀ", vi: "Danh mục sản phẩm" },
    user_master_button_label: { ja: "担当者ﾏｽﾀ", vi: "Danh mục người phụ trách" },
    selected_csv_button_label: { ja: "選択項目 CSV", vi: "CSV mục đã chọn" },
    selected_delete_button_label: { ja: "選択項目 削除", vi: "Xóa mục đã chọn" },
    status_header: { ja: "状態", vi: "Trạng thái" },
    arrangementnumber_header: { ja: "手配番号", vi: "Số chỉ thị" },
    workinghours_header: { ja: "日勤夜勤区分", vi: "Ca ngày / ca đêm" },
    workperformancedate_header: { ja: "作業実績日", vi: "Ngày làm" },
    workmannumber_header: { ja: "作業担当者", vi: "Người phụ trách" },
    approver_header: { ja: "承認者", vi: "Người phê duyệt" },
    wastesorting_header: { ja: "廃棄物分別", vi: "Phân loại rác" },
    operation_header: { ja: "操作項目", vi: "Thao tác" },
    no_data_message: { ja: "表示する仕上げ日報がありません。", vi: "Không có báo cáo hoàn thiện để hiển thị." },
    logout_label: { ja: "Logout", vi: "Đăng xuất" }
};

const placeholderTranslationMap = [
    {
        selector: "#searchInput",
        ja: "状態・手配番号・日勤夜勤区分・作業日・担当者・承認者・廃棄物分別・品番・品名で検索",
        vi: "Tìm theo trạng thái, số chỉ thị, ca ngày/đêm, ngày làm, người phụ trách, người phê duyệt, phân loại rác, mã sản phẩm, tên sản phẩm"
    }
];

const messageTranslationMap = {
    single_delete_confirm: { ja: "削除してよろしいですか？", vi: "Bạn có chắc muốn xóa không?" },
    selected_delete_required: { ja: "削除する項目を選択してください。", vi: "Hãy chọn mục cần xóa." },
    selected_delete_confirm: { ja: "選択した項目を削除してよろしいですか？", vi: "Bạn có chắc muốn xóa các mục đã chọn không?" },
    selected_csv_required: { ja: "CSV出力する項目を選択してください。", vi: "Hãy chọn mục cần xuất CSV." },
    approved_only: { ja: "状態が承認の項目のみCSV出力できます。", vi: "Chỉ các mục có trạng thái đã phê duyệt mới có thể xuất CSV." },
    selected_csv_confirm: { ja: "選択した項目をダウンロードしてよろしいですか？", vi: "Bạn có chắc muốn tải xuống các mục đã chọn không?" },
    download_confirm: { ja: "ダウンロードしてよろしいですか？", vi: "Bạn có chắc muốn tải xuống không?" }
};

// 指定IDの固定文言を、現在の表示言語に合わせて置き換える。
function setTranslatedText(id, language) {
    const element = document.getElementById(id);
    const translation = translationMap[id];

    if (!element || !translation) {
        return;
    }

    element.textContent = translation[language];
}

function updatePlaceholders(language) {
    // 検索値は変更せず、入力欄の案内文だけを切り替える。
    placeholderTranslationMap.forEach(function(item) {
        document.querySelectorAll(item.selector).forEach(function(element) {
            element.placeholder = item[language];
        });
    });
}

function updateDataText(language) {
    // 行内ボタンなど、同じ文言が複数ある要素を一括で切り替える。
    document.querySelectorAll(".translate-text[data-ja][data-vi]").forEach(function(element) {
        element.textContent = element.getAttribute("data-" + language);
    });
}

// confirm/alertで使うメッセージは、画面文言と同じ言語で返す。
function getTranslatedMessage(key) {
    const translation = messageTranslationMap[key];
    return translation ? translation[currentLanguage] : "";
}

// 一覧画面の固定文言、検索placeholder、行内ボタン文言をまとめて切り替える。
function applyLanguage(language) {
    Object.keys(translationMap).forEach(function(id) {
        setTranslatedText(id, language);
    });

    updatePlaceholders(language);
    updateDataText(language);

    const toggleBtnLabel = document.querySelector("#toggle-language-btn .translation-label");
    if (toggleBtnLabel) {
        toggleBtnLabel.textContent = language === "ja" ? "Dịch văn bản" : "翻訳";
    }
}

// 翻訳ボタン押下時に日本語/ベトナム語を切り替える。
function toggleLanguage() {
    currentLanguage = currentLanguage === "ja" ? "vi" : "ja";
    applyLanguage(currentLanguage);
}

/* ==================================================
   1. アラート非表示処理
   --------------------------------------------------
   入力欄にフォーカスしたら、表示中のメッセージを非表示にする。
================================================== */
const forms = document.getElementsByClassName("form-control");
const alerts = document.getElementsByClassName("alert");

for (let i = 0; i < forms.length; i++) {
    forms[i].addEventListener("focus", () => {
        for (let j = 0; j < alerts.length; j++) {
            alerts[j].style.display = "none";
        }
    });
}


/* ==================================================
   2. CSVダウンロード確認
   --------------------------------------------------
   行単位のCSVボタン押下時に確認する。
   OKの場合は、見た目を無効化状態に変更し、
   sessionStorage に状態を保存する。
================================================== */
function confirmDownload(message, id) {

    const confirmed = confirm(getTranslatedMessage("download_confirm"));

    if (!confirmed) {
        return false;
    }

    const downloadBtn = document.getElementById("downloadBtn_" + id);

    if (downloadBtn) {
        downloadBtn.classList.add("disabled");
        downloadBtn.classList.remove("btn-success");
        downloadBtn.classList.add("btn-dark");
        downloadBtn.style.backgroundColor = "black";
    }

    sessionStorage.setItem("downloadBtnDisabled_" + id, "true");

    return true;
}


/* ==================================================
   3. 全選択 / 全解除
   --------------------------------------------------
   ヘッダーのチェックボックスを押すと、
   一覧内の selectedIds を全選択・全解除する。
================================================== */
function toggleSelectAll(source) {

    const checkboxes = document.getElementsByName("selectedIds");

    for (let i = 0; i < checkboxes.length; i++) {
        checkboxes[i].checked = source.checked;
    }
}


/* ==================================================
   4. 選択項目削除チェック
   --------------------------------------------------
   選択項目削除ボタンを押した際、
   1件も選択されていない場合は送信を止める。
================================================== */
function confirmSelectedDelete() {

    const checkedItems =
            document.querySelectorAll("input[name='selectedIds']:checked");

    if (checkedItems.length === 0) {
        alert(getTranslatedMessage("selected_delete_required"));
        return false;
    }

    return confirm(getTranslatedMessage("selected_delete_confirm"));
}

// 行単位の削除前確認。削除対象IDはリンク側で指定済みのため、ここでは確認だけ行う。
function confirmSingleDelete() {
    // 行内削除ボタンは、先にhiddenへ対象IDをセットしたうえで確認する。
    return confirm(getTranslatedMessage("single_delete_confirm"));
}


/* ==================================================
   5. 選択項目CSV確認
   --------------------------------------------------
   選択項目CSVボタンを押した際、
   1件も選択されていない場合は送信を止める。
   選択された行のCSVボタンも見た目上は無効化する。
================================================== */
function confirmAndDisableSelected() {

    const checkedItems =
            document.querySelectorAll("input[name='selectedIds']:checked");

    if (checkedItems.length === 0) {
        alert(getTranslatedMessage("selected_csv_required"));
        return false;
    }

    const notApprovedItems =
            Array.from(checkedItems).filter(function(checkbox) {
                return checkbox.getAttribute("data-status") !== "承認";
            });

    if (notApprovedItems.length > 0) {
        alert(getTranslatedMessage("approved_only"));
        return false;
    }

    const confirmed =
            confirm(getTranslatedMessage("selected_csv_confirm"));

    if (!confirmed) {
        return false;
    }

    checkedItems.forEach(function(checkbox) {

        const id = checkbox.value;
        const downloadBtn = document.getElementById("downloadBtn_" + id);

        if (downloadBtn) {
            downloadBtn.classList.add("disabled");
            downloadBtn.classList.remove("btn-success");
            downloadBtn.classList.add("btn-dark");
            downloadBtn.style.backgroundColor = "black";

            sessionStorage.setItem("downloadBtnDisabled_" + id, "true");
        }
    });

    return true;
}


/* ==================================================
   6. CSVボタン状態復元・承認以外のCSV無効化
   --------------------------------------------------
   画面読込時に以下を実行する。
   1. sessionStorage に保存したCSVボタン無効状態を復元
   2. data-status が「承認」以外のCSVボタンを無効化
================================================== */
document.addEventListener("DOMContentLoaded", function() {

    const downloadButtons =
            document.querySelectorAll("a[id^='downloadBtn_']");

    downloadButtons.forEach(function(button) {

        const id = button.id.replace("downloadBtn_", "");
        const isDisabled =
                sessionStorage.getItem("downloadBtnDisabled_" + id);

        if (isDisabled === "true") {
            button.classList.add("disabled");
            button.classList.remove("btn-success");
            button.classList.add("btn-dark");
            button.style.backgroundColor = "black";
        }

        const status = button.getAttribute("data-status");

        if (status !== "承認") {
            button.classList.remove("btn-success");
            button.classList.add("btn-dark", "disabled");
            button.style.backgroundColor = "black";
            button.removeAttribute("href");
            button.removeAttribute("onclick");
            button.style.pointerEvents = "none";
            button.style.opacity = "0.5";
        }
    });

    applyLanguage(currentLanguage);
});
</script>

</body>
</html>
