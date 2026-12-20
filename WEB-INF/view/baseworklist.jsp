<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="model.*,java.util.*"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%-- 
    製品情報マスタ一覧画面。
    製品情報マスタの検索、更新、削除、CSV出力を行う。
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
       1. 製品情報ﾏｽﾀ：一覧データ取得
       --------------------------------------------------
       BaseWorkList Servlet 側で
       request.setAttribute("baseworklist", baseworklist);
       されている一覧データを受け取る。

       今回は品番・品名のみを1行単位で表示する。
    ================================================== */
    List<BaseWorkInfo> baseworklist =
            (List<BaseWorkInfo>) request.getAttribute("baseworklist");

    if (baseworklist == null) {
        baseworklist = new ArrayList<BaseWorkInfo>();
    }


    /* ==================================================
       2. メッセージ取得
       --------------------------------------------------
       登録・更新・削除後のメッセージを表示する。
       msg は request または session から取得する。
       表示後は session の msg / err を削除する。
    ================================================== */
    String err = (String) request.getAttribute("err");

    if (err == null) {
        err = (String) session.getAttribute("err");
    }

    String msg = (String) request.getAttribute("msg");

    if (msg == null) {
        msg = (String) session.getAttribute("msg");
    }

    session.removeAttribute("err");
    session.removeAttribute("msg");


    /* ==================================================
       3. ログインユーザー取得
       --------------------------------------------------
       ヘッダー表示、および削除ボタン表示制御に使用する。
    ================================================== */
    User loginUser = (User) session.getAttribute("loginUser");
    boolean isAdmin = loginUser != null && "管理者".equals(loginUser.getAuthority());


    /* ==================================================
       4. 検索キーワード取得
       --------------------------------------------------
       検索後も検索欄に入力値を残すために使用する。
    ================================================== */
    String searchKeyword = request.getParameter("searchKeyword");

    if (request.getAttribute("searchKeyword") != null) {
        searchKeyword = (String) request.getAttribute("searchKeyword");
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
    int totalCount = totalCountValue == null ? baseworklist.size() : totalCountValue.intValue();

    String encodedSearchKeyword = java.net.URLEncoder.encode(searchKeyword, "UTF-8");
    String pagingBaseUrl = request.getContextPath()
            + "/BaseWorkList?searchKeyword=" + encodedSearchKeyword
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
     一覧画面共通スタイルは app-common.css に集約して使用する。
================================================== -->
<link rel="stylesheet" type="text/css"
      href="${pageContext.request.contextPath}/css/app-common.css?v=20260630_common">

<title>DailyFinishingWork</title>
</head>

<body>

<!-- ==================================================
     ヘッダー
     --------------------------------------------------
     名前マスタ一覧と同じ構成。
================================================== -->
<header>
    <ul> 
        <!-- loginUser分岐処理 -->
        <% if(loginUser != null) { %>
        <li class="contact"><c:out value="${loginUser.name}"/>:ﾛｸﾞｲﾝ中</li>
        <% } else { %>
        <li class="contact"><c:out value="localuser"/>:ﾛｸﾞｲﾝ中</li>
        <% } %>
    </ul>
</header>

<!-- ==================================================
     メインコンテナ
================================================== -->
<div class="container-fluid list-page-container">

    <!-- ==================================================
         メッセージ表示：エラー
    ================================================== -->
    <% if (err != null) { %>
        <div class="alert alert-danger d-flex align-items-start" role="alert">
            <i class="bi bi-info-circle-fill custom-alert-icon"></i>
            <div class="custom-alert-text">
                <%= err %>
            </div>
        </div>
    <% } %>


    <!-- ==================================================
         メッセージ表示：通常メッセージ
    ================================================== -->
    <% if (msg != null) { %>
        <div class="alert alert-success d-flex align-items-start" role="alert">
            <i class="bi bi-info-circle-fill custom-alert-icon"></i>
            <div class="custom-alert-text">
                <%= msg %>
            </div>
        </div>
    <% } %>


    <!-- ==================================================
         画面タイトル
    ================================================== -->
    <h4 class="list-page-title">
        製品情報ﾏｽﾀ一覧
    </h4>


    <!-- ==================================================
         検索エリア
         --------------------------------------------------
         名前マスタ一覧と同じ見た目。
         製品情報マスタは品番・品名で検索。
    ================================================== -->
    <div class="search-area">

        <form action="<%= request.getContextPath() %>/BaseWorkList"
              method="post">

            <input type="hidden" name="action" value="searchKeyword">
            <%-- 検索実行時は1ページ目へ戻し、表示件数は維持する。 --%>
            <input type="hidden" name="page" value="1">

            <input type="text"
                   id="searchInput"
                   name="searchKeyword"
                   class="form-control search-input"
                   value="<%= escapeHtml(searchKeyword) %>"
                   placeholder="品番・品名で検索">

            <label class="page-size-label" for="pageSize">表示件数</label>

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
                検索
            </button>

        </form>

    </div>


    <!-- ==================================================
         一覧操作・テーブルフォーム
         --------------------------------------------------
         名前マスタ一覧と同じ操作ボタン配置。
         削除系はPOST送信に統一する。
    ================================================== -->
    <form action="<%= request.getContextPath() %>/BaseWorkList"
          method="post">

        <%-- 削除・CSV後も検索条件、ページ番号、表示件数を維持する。 --%>
        <input type="hidden" name="searchKeyword" value="<%= escapeHtml(searchKeyword) %>">
        <input type="hidden" name="page" value="<%= currentPage %>">
        <input type="hidden" name="pageSize" value="<%= pageSize %>">

        <!-- ==================================================
             操作ボタンエリア
        ================================================== -->
        <div class="list-button-area">

            <!-- 新規作成 -->
            <% if (isAdmin) { %>
                <button type="button"
                        class="btn btn-info list-action-btn"
                        onclick="location.href='<%= request.getContextPath() %>/BaseWorkForm'">
                    <i class="bi bi-plus-circle"></i>
                    新規作成
                </button>
            <% } %>

            <!-- 一覧更新 -->
            <button type="button"
                    class="btn btn-secondary list-action-btn"
                    onclick="location.href='<%= request.getContextPath() %>/BaseWorkList'">
                <i class="bi bi-arrow-clockwise"></i>
                一覧更新
            </button>

            <!-- 選択項目CSV -->
            <% if (isAdmin) { %>
                <button type="submit"
                        name="action"
                        value="downloadSelected"
                        class="btn btn-success list-action-btn"
                        onclick="return confirmAndDisableSelected();">
                    <i class="bi bi-filetype-csv"></i>
                    選択項目 CSV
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
                    選択項目 削除
                </button>
            <% } %>

        </div>


        <!-- ==================================================
             製品情報マスタ一覧テーブル
             --------------------------------------------------
             品番・品名を1行単位で表示する。
        ================================================== -->
        <% if (!baseworklist.isEmpty()) { %>

            <div class="list-table-wrap">

                <table class="table table-bordered product-component-list-table">

                    <thead>
                        <tr>
                            <!-- 全選択チェック -->
                            <th class="check-cell">
                                <input type="checkbox"
                                       id="selectAll"
                                       onclick="toggleSelectAll(this)">
                            </th>

                            <th style="width: 180px;">品番</th>
                            <th>品名</th>

                            <th class="operation-cell">操作</th>
                        </tr>
                    </thead>

                    <tbody>

                        <%
                            /* ==================================================
                               製品情報を1行ずつ表示
                            ================================================== */
                            for (BaseWorkInfo item : baseworklist) {
                        %>

                            <tr>

                                <!-- ==================================================
                                     チェックボックス
                                     --------------------------------------------------
                                     選択削除時に selectedIds としてIDを送信する。
                                ================================================== -->
                                <td class="select-cell">
                                    <input type="checkbox"
                                           name="selectedIds"
                                           value="<%= item.getId() %>">
                                </td>


                                <!-- ==================================================
                                     基本情報
                                ================================================== -->
                                <td><%= item.getPartnumber() %></td>
                                <td><%= item.getProductname() %></td>


                                <!-- ==================================================
                                     操作ボタン
                                     --------------------------------------------------
                                     更新：
                                       BaseWorkFormへGET遷移する。

                                     削除：
                                       BaseWorkListへPOST送信する。
                                ================================================== -->
                                <td class="operation-cell">

                                    <!-- 更新ボタン -->
                                    <% if (isAdmin) { %>
                                        <a href="<%= request.getContextPath() %>/BaseWorkForm?action=update&id=<%= item.getId() %>"
                                           class="btn btn-primary btn-sm">
                                            <i class="bi bi-pencil-square"></i>
                                            更新
                                        </a>
                                    <% } %>

                                    <!-- 削除ボタン -->
                                    <% if (isAdmin) { %>
                                        <button type="submit"
                                                name="action"
                                                value="delete"
                                                class="btn btn-danger btn-sm"
                                                onclick="document.getElementById('deleteId').value='<%= item.getId() %>'; return confirm('削除してよろしいですか？');">
                                            <i class="bi bi-trash"></i>
                                            削除
                                        </button>
                                    <% } %>

                                    <!-- CSVボタン -->
                                    <% if (isAdmin) { %>
                                        <a href="<%= request.getContextPath() %>/BaseWorkList?action=download&id=<%= item.getId() %>&searchKeyword=<%= encodedSearchKeyword %>&page=<%= currentPage %>&pageSize=<%= pageSize %>"
                                           id="downloadBtn_<%= item.getId() %>"
                                           class="btn btn-success btn-sm"
                                           onclick="return confirmDownload('ダウンロードしてよろしいですか？', '<%= item.getId() %>');">
                                            <i class="bi bi-filetype-csv"></i>
                                            CSV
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

        <% } else { %>

            <!-- ==================================================
                 データなし表示
            ================================================== -->
            <div class="no-data-message">
                表示する製品情報マスタがありません。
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
             行内の削除ボタンを押したときに、
             JavaScriptでここへ削除対象IDをセットする。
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
            <a href="<%= request.getContextPath() %>/BaseWorkGList">
                戻る
            </a>
        </li>
    </ul>
</footer>


<script>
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
   2. 全選択 / 全解除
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
   3. 選択削除チェック
   --------------------------------------------------
   選択項目削除ボタンを押した際、
   1件も選択されていない場合は送信を止める。
================================================== */
function confirmSelectedDelete() {
    const checkedItems = document.querySelectorAll("input[name='selectedIds']:checked");

    if (checkedItems.length === 0) {
        alert("削除する項目を選択してください。");
        return false;
    }

    return confirm("選択した項目を削除してよろしいですか？");
}


/* ==================================================
   4. CSVダウンロード確認
================================================== */
function confirmDownload(message, id) {
    const confirmed = confirm(message);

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
   5. 選択項目CSV確認
================================================== */
function confirmAndDisableSelected() {
    const checkedItems = document.querySelectorAll("input[name='selectedIds']:checked");

    if (checkedItems.length === 0) {
        alert("CSV出力する項目を選択してください。");
        return false;
    }

    const confirmed =
            confirm("選択した項目をダウンロードしてよろしいですか？");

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
</script>

</body>
</html>
