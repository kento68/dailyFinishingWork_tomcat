<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="model.*,java.util.*"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%@ page import="java.util.List" %>
<%@ page import="java.util.ArrayList" %>

<%@ page import="model.BaseWorkGInfo" %>
<%@ page import="model.FinishingInfo" %>
<%@ page import="model.BaseWorkInfo" %>
<%@ page import="model.UserInfo" %>

<%-- 
    仕上げ日報入力画面。
    基本情報とA～Fの仕上げ明細を1画面で入力する。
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

    private boolean hasTextValue(String value) {
        return value != null && !value.trim().equals("");
    }

    // ------------------------------------------------------------
    // 処理概要：仕上げ明細行が実際に入力された行か判定する
    // 目的　　：過去保存された未使用行の0を画面へ戻し、入力予定のない行まで必須扱いになることを防止する
    // 注意点　：作業内容や不良コードなど業務上の入力がある行は、数量0でも入力済み行として扱う
    // ------------------------------------------------------------
    private boolean hasFinishingRowValue(FinishingInfo info) {
        if (info == null) {
            return false;
        }

        return hasTextValue(info.getWorkdetails())
                || hasTextValue(info.getWorker())
                || hasTextValue(info.getPartnumber())
                || hasTextValue(info.getProductname())
                || hasTextValue(info.getMoldingdate())
                || hasTextValue(info.getDefectclassificationcode1())
                || hasTextValue(info.getDefectclassificationcode2())
                || hasTextValue(info.getDefectclassificationcode3())
                || hasTextValue(info.getDefectclassificationcode4())
                || hasTextValue(info.getDefectclassificationcode5())
                || hasTextValue(info.getDefectclassificationcode6())
                || info.getGoodquantity() != 0
                || info.getTotalnumberdefects() != 0
                || info.getTotal() != 0
                || info.getWorktime() != 0.0f;
    }

    private String userOptions(List<UserInfo> userinfolist, String selectedValue) {
        StringBuilder options = new StringBuilder();
        options.append("<option value=\"\" data-ja=\"選択してください\" data-vi=\"Hãy lựa chọn\">選択してください</option>");

        if (userinfolist == null) {
            return options.toString();
        }

        String selected = selectedValue == null ? "" : selectedValue;

        for (UserInfo userinfo : userinfolist) {
            String name = userinfo.getName() == null ? "" : userinfo.getName();

            if (name.trim().equals("")) {
                continue;
            }

            options.append("<option value=\"")
                    .append(escapeHtml(name))
                    .append("\"");

            if (name.equals(selected)) {
                options.append(" selected");
            }

            options.append(">")
                    .append(escapeHtml(name))
                    .append("</option>");
        }

        return options.toString();
    }

    // ------------------------------------------------------------
    // 処理概要：承認印の選択肢をログイン者本人のみに制限する
    // 目的　　：ログイン者以外の承認者を選択できないようにし、不正な承認登録を防止する
    // 注意点　：サーバー側でも同じ制御を行い、画面改ざんや直接POSTにも対応する
    // ------------------------------------------------------------
    private String approverStampOptions(User loginUser, String selectedValue) {
        StringBuilder options = new StringBuilder();
        options.append("<option value=\"\">選択</option>");

        String loginUserName = loginUser == null || loginUser.getName() == null
                ? "" : loginUser.getName().trim();

        String authority = loginUser == null || loginUser.getAuthority() == null
                ? "" : loginUser.getAuthority().trim();

        String selected = selectedValue == null ? "" : selectedValue;

        if (!"管理者".equals(authority) && !"承認者".equals(authority)) {
            if (!selected.equals("")) {
                options.append("<option value=\"")
                        .append(escapeHtml(selected))
                        .append("\" selected>")
                        .append(escapeHtml(selected))
                        .append("</option>");
            }
            return options.toString();
        }

        if (!loginUserName.equals("")) {
            options.append("<option value=\"")
                    .append(escapeHtml(loginUserName))
                    .append("\"");

            if (loginUserName.equals(selected)) {
                options.append(" selected");
            }

            options.append(">")
                    .append(escapeHtml(loginUserName))
                    .append("</option>");
        }

        return options.toString();
    }

    private String defectOptionsHtml(String[][] defectOptions, String selectedValue) {
        StringBuilder options = new StringBuilder();
        options.append("<option value=\"\"></option>");

        String selected = selectedValue == null ? "" : selectedValue;

        for (int i = 0; i < defectOptions.length; i++) {
            String optionValue = defectOptions[i][0];
            String optionText = defectOptions[i][1];

            options.append("<option value=\"")
                    .append(escapeHtml(optionValue))
                    .append("\"");

            if (optionValue.equals(selected)) {
                options.append(" selected");
            }

            options.append(">")
                    .append(escapeHtml(optionText))
                    .append("</option>");
        }

        return options.toString();
    }

    // 作業内容の選択肢を生成する。E～Nの追加工程は保存値のカタカナを半角に統一する。
    private String workDetailsOptionsHtml(String selectedValue, boolean isResinGroup) {
        String[][] workOptions = {
                {"A:磨き", "A", "A"},
                {"B:バリ取り", "B", "B"},
                {"C:検査", "C", "C"},
                {"'C:検査後ﾁｪｯｸ", "'C", "'C sau"},
                {"B+C:ﾑﾗ,ﾃｶﾘ検査", "B+C", "B+C"},
                {"D:詰め替え", "D", "D"},
                {"E:ｼｰﾙ貼り", "E", "E"},
                {"F:梱包", "F", "F"},
                {"G:印刷", "G", "G"},
                {"H:ｲﾝｻｰﾄ", "H", "H"},
                {"I:ｱｳﾄｻｰﾄ", "I", "I"},
                {"J:ｱﾆｰﾙ", "J", "J"},
                {"K:組付け", "K", "K"},
                {"L:選別", "L", "L"},
                {"M:ﾀﾞﾌﾞﾙﾁｪｯｸ", "M", "M"},
                {"N:手直し", "N", "N"}
        };

        String selected = selectedValue == null ? "" : selectedValue;
        // 旧名称で保存済みの日報もEを選択表示し、編集時に作業内容が未選択になることを防ぐ。
        if ("E:ｼｰﾙ".equals(selected)) {
            selected = "E:ｼｰﾙ貼り";
        }
        StringBuilder options = new StringBuilder();

        options.append("<option value=\"\" data-ja=\"選択\" data-vi=\"Chọn\">選択</option>");

        for (int i = 0; i < workOptions.length; i++) {
            String optionValue = workOptions[i][0];
            // ゴムGはA～D（'C・B+Cを含む）、樹脂GはA～Nから'C・B+Cを除く。
            boolean allowed = isResinGroup ? (i != 3 && i != 4) : i <= 5;
            if (!allowed && !optionValue.equals(selected)) {
                continue;
            }
            // 候補には記号と作業名を表示する。保存値は既存のまま維持し、表示上のカタカナのみ半角にする。
            String optionJa = optionValue.replace(":", "：").replace("バリ", "ﾊﾞﾘ");
            String[] workNamesVi = {"Mài", "Bạt nhựa thừa", "Kiểm tra", "Kiểm tra sau kiểm tra",
                    "Kiểm tra không đều, bóng", "Đổi thùng", "Dán nhãn", "Đóng gói", "In",
                    "Insert", "Outsert", "Ủ nhiệt", "Lắp ráp", "Phân loại", "Kiểm tra lần hai", "Sửa lại"};
            String optionVi = workOptions[i][1] + "：" + workNamesVi[i];

            options.append("<option value=\"")
                    .append(escapeHtml(optionValue))
                    .append("\" data-ja=\"")
                    .append(escapeHtml(optionJa))
                    .append("\" data-vi=\"")
                    .append(escapeHtml(optionVi))
                    .append("\"");

            // 過去の日報の選択済み値は保持するが、対象外の分類を新たに選択することはできない。
            if (!allowed) {
                options.append(" hidden");
            }
            if (optionValue.equals(selected)) {
                options.append(" selected");
            }

            options.append(">")
                    .append(escapeHtml(optionJa))
                    .append("</option>");
        }

        return options.toString();
    }
%>

<%
    BaseWorkGInfo baseworkinfo = (BaseWorkGInfo) request.getAttribute("baseworkinfo");
    // Servletが確定した区分で表示と入力条件を分け、再編集時も保存済み区分を使用する。
    boolean isResinGroup = BaseWorkGInfo.GROUP_RESIN.equals(request.getAttribute("workGroup"));

    List<FinishingInfo> finishinginfolist =
            (List<FinishingInfo>) request.getAttribute("finishinginfolist");

    List<BaseWorkInfo> partnumberList =
            (List<BaseWorkInfo>) request.getAttribute("partnumberList");

    List<UserInfo> userinfolist =
            (List<UserInfo>) request.getAttribute("userinfolist");

    if (finishinginfolist == null) {
        finishinginfolist = new ArrayList<FinishingInfo>();
    }

    if (partnumberList == null) {
        partnumberList = new ArrayList<BaseWorkInfo>();
    }

    if (userinfolist == null) {
        userinfolist = new ArrayList<UserInfo>();
    }

    // ==================================================
    // 仕上げ明細：finishinginfo
    // A～F の複数行
    // ==================================================
    String[] finishingLabels = {"A", "B", "C", "D", "E", "F"};

    String[] workdetailsValue = {"", "", "", "", "", ""};
   
    String[] partnumberValue = {"", "", "", "", "", ""};
    String[] productnameValue = {"", "", "", "", "", ""};
    String[] moldingdateValue = {"", "", "", "", "", ""};

    String[] goodquantityValue = {"", "", "", "", "", ""};
    String[] totalnumberdefectsValue = {"", "", "", "", "", ""};

    String[] defectclassificationcode1Value = {"", "", "", "", "", ""};
    String[] numberdefects1Value = {"", "", "", "", "", ""};

    String[] defectclassificationcode2Value = {"", "", "", "", "", ""};
    String[] numberdefects2Value = {"", "", "", "", "", ""};

    String[] defectclassificationcode3Value = {"", "", "", "", "", ""};
    String[] numberdefects3Value = {"", "", "", "", "", ""};

    String[] defectclassificationcode4Value = {"", "", "", "", "", ""};
    String[] numberdefects4Value = {"", "", "", "", "", ""};

    String[] defectclassificationcode5Value = {"", "", "", "", "", ""};
    String[] numberdefects5Value = {"", "", "", "", "", ""};

    String[] defectclassificationcode6Value = {"", "", "", "", "", ""};
    String[] numberdefects6Value = {"", "", "", "", "", ""};

    String[] totalValue = {"", "", "", "", "", ""};
    String[] worktimeValue = {"", "", "", "", "", ""};
    String[] workerValue = {"", "", "", "", "", ""};

    for (FinishingInfo info : finishinginfolist) {
        for (int i = 0; i < finishingLabels.length; i++) {
            if (finishingLabels[i].equals(info.getColumnlabel())) {
                if (!hasFinishingRowValue(info)) {
                    continue;
                }

                workdetailsValue[i] =
                        info.getWorkdetails() == null ? "" : info.getWorkdetails();

                workerValue[i] =
                        info.getWorker() == null ? "" : info.getWorker();

                partnumberValue[i] =
                        info.getPartnumber() == null ? "" : info.getPartnumber();

                productnameValue[i] =
                        info.getProductname() == null ? "" : info.getProductname();

                moldingdateValue[i] =
                        info.getMoldingdate() == null ? "" : info.getMoldingdate().replace("/", "-");

                if (moldingdateValue[i].length() >= 10) {
                    moldingdateValue[i] = moldingdateValue[i].substring(0, 10);
                }

                goodquantityValue[i] = String.valueOf(info.getGoodquantity());
                totalnumberdefectsValue[i] = String.valueOf(info.getTotalnumberdefects());

                defectclassificationcode1Value[i] =
                        info.getDefectclassificationcode1() == null ? "" : info.getDefectclassificationcode1();
                numberdefects1Value[i] =
                        defectclassificationcode1Value[i].equals("") ? "" : String.valueOf(info.getNumberdefects1());

                defectclassificationcode2Value[i] =
                        info.getDefectclassificationcode2() == null ? "" : info.getDefectclassificationcode2();
                numberdefects2Value[i] =
                        defectclassificationcode2Value[i].equals("") ? "" : String.valueOf(info.getNumberdefects2());

                defectclassificationcode3Value[i] =
                        info.getDefectclassificationcode3() == null ? "" : info.getDefectclassificationcode3();
                numberdefects3Value[i] =
                        defectclassificationcode3Value[i].equals("") ? "" : String.valueOf(info.getNumberdefects3());

                defectclassificationcode4Value[i] =
                        info.getDefectclassificationcode4() == null ? "" : info.getDefectclassificationcode4();
                numberdefects4Value[i] =
                        defectclassificationcode4Value[i].equals("") ? "" : String.valueOf(info.getNumberdefects4());

                defectclassificationcode5Value[i] =
                        info.getDefectclassificationcode5() == null ? "" : info.getDefectclassificationcode5();
                numberdefects5Value[i] =
                        defectclassificationcode5Value[i].equals("") ? "" : String.valueOf(info.getNumberdefects5());

                defectclassificationcode6Value[i] =
                        info.getDefectclassificationcode6() == null ? "" : info.getDefectclassificationcode6();
                numberdefects6Value[i] =
                        defectclassificationcode6Value[i].equals("") ? "" : String.valueOf(info.getNumberdefects6());

                totalValue[i] = String.valueOf(info.getTotal());
                worktimeValue[i] = String.valueOf(info.getWorktime());
            }
        }
    }

    // ==================================================
    // 不良分類コード選択肢
    // ==================================================
    String[][] defectOptions = {
        {"1001", "1001:異物(黒･混入･ｱｸﾘﾙ･樹脂ｶｽ)"},
        {"1002", "1002:ｼｮｰﾄ"},
        {"1003", "1003:ﾃｶﾘ"},
        {"1004", "1004:ｷｬﾋﾞﾄﾗﾚ"},
        {"1005", "1005:ｷｽﾞ"},
        {"1006", "1006:ｳｴﾙﾄﾞ"},
        {"1007", "1007:ﾊﾞﾘ"},
        {"1008", "1008:ﾜﾚ"},
        {"1009", "1009:ﾋｹ"},
        {"1010", "1010:強制廃棄"},
        {"1011", "1011:ﾌﾗｯｼｭ"},
        {"1012", "1012:ｷﾎｳ､ｴｱ"},
        {"1013", "1013:ｺﾞﾑ流れ"},
        {"1014", "1014:ｺﾞﾑ付着"},
        {"1015", "1015:ﾔｹ"},
        {"1016", "1016:欠け"},
        {"1017", "1017:その他"},
        {"1019", "1019:油汚れ･油ｸﾓﾘ表面･裏面"},
        {"1020", "1020:ｹﾞｰﾄ凹凸"},
        {"1021", "1021:ｶﾞｽｸﾓﾘ"},
        {"1022", "1022:ﾑﾗ"},
        {"1023", "1023:白化"},
        {"1024", "1024:剥離"},
        {"1025", "1025:糸引き"},
        {"1026", "1026:ﾍｺﾐ"},
        {"1027", "1027:異物(毛)"},
        {"1028", "1028:予備に本体材料付着"},
        {"1029", "1029:異物(予備ﾊﾞﾘ､ｶｽ)"},
        {"1030", "1030:変形"},
        {"1031", "1031:ｱｸ"},
        {"1032", "1032:寸法不良"},
        {"1033", "1033:ｱﾊﾞﾀ"},
        {"1034", "1034:端子変形"},
        {"1035", "1035:界面不良"},
        {"1036", "1036:ﾛｸﾛ不良"},
        {"1037", "1037:一次成形不良"},
        {"1038", "1038:汚れ"},
        {"1039", "1039:仕上げﾐｽ"},
        {"1040", "1040:ﾌｨﾙﾑ貼りﾐｽ"},
        {"1041", "1041:ﾛｯｸｱｳﾄ"},
        {"1042", "1042:ｼﾙﾊﾞｰ"},
        {"1043", "1043:捨てｼｮｯﾄ"},
        {"1044", "1044:ｺﾝﾍﾞｱ落下"},
        {"1045", "1045:BH後不良"},
        {"1046", "1046:凸加工不良"},
        {"1047", "1047:検査ｻﾝﾌﾟﾙ破棄"},
        {"1048", "1048:溶着不良(浮き･段差)"},
	    {"1049","1049:ｶｼﾞﾘ"},
	    {"1050","1050:1次ｼｮｰﾄ"},
	    {"1051","1051:2次ｼｮｰﾄ"},
	    {"1052","1052:1次ﾊﾞﾘ"},
	    {"1053","1053:2次ﾊﾞﾘ"},
	    {"1054","1054:ｹﾞｰﾄ詰まり"},
	    {"1055","1055:二次付着"},
	    {"1056","1056:刻印不良"},
	    {"1057","1057:駄肉"},
	    {"1058","1058:塗装外注先不良"},
	    {"1059","1059:塗装品検査不良"},
	    {"1060","1060:二次剥がれ"},
	    {"1061","1061:打痕"},
	    {"1062","1062:異物(金属)"},
	    {"1063","1063:ｺｰﾙﾄﾞｽﾗｸﾞ"}
    };

    // ==================================================
    // 親テーブル：baseworkinfo
    // ==================================================
    String id = "";

    if (baseworkinfo != null && baseworkinfo.getId() > 0) {
        id = String.valueOf(baseworkinfo.getId());
    }

    String flag = baseworkinfo == null ? "" : String.valueOf(baseworkinfo.getFlag());
    String arrangementnumber = baseworkinfo == null ? "" : baseworkinfo.getArrangementnumber();
    String workinghours = baseworkinfo == null ? "" : baseworkinfo.getWorkinghours();
    String status = baseworkinfo == null ? "" : baseworkinfo.getStatus();

    String workperformancedate =
            baseworkinfo == null ? "" : baseworkinfo.getWorkperformancedate();

    if (workperformancedate == null) {
        workperformancedate = "";
    }

    workperformancedate = workperformancedate.replace("/", "-");

    if (workperformancedate.length() >= 10) {
        workperformancedate = workperformancedate.substring(0, 10);
    }

    String workmannumber = baseworkinfo == null ? "" : baseworkinfo.getWorkmannumber();
    String approver = baseworkinfo == null ? "" : baseworkinfo.getApprover();
    String wastesorting = baseworkinfo == null ? "" : baseworkinfo.getWastesorting();

    String err = (String) request.getAttribute("err");
    String msg = (String) request.getAttribute("msg");

    User loginUser = (User) session.getAttribute("loginUser");
%>

<!DOCTYPE html>
<html lang="ja">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no">

<!-- Bootstrap Icons（アイコンフォント）をCDNから読み込み -->
<!-- Bootstrap 4.0.0-beta のCSSをCDNから読み込み -->
<!-- アプリケーション固有のスタイルシートを読み込み（JSPのコンテキストパスを使用） -->
<link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
<link rel="stylesheet" href="https://maxcdn.bootstrapcdn.com/bootstrap/4.0.0-beta/css/bootstrap.min.css"
      integrity="sha384-/Y6pD6FV/Vv2HJnA6t+vslU6fwYXjCFtcEpHbNJ0lyAFsXTsjBbfaDjzALeQsN6M"
      crossorigin="anonymous">
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/app-common.css?v=20261028_partnumber1">

<title>DailyFinishingWork</title>
</head>

<body>

<div class="container-fluid" style="margin-top:20px;">

<% if (err != null) { %>
<div class="alert alert-danger d-flex align-items-start" role="alert">
  <i class="bi bi-info-circle-fill custom-alert-icon"></i>　　
  <div class="custom-alert-text">
    <%= err %>
  </div>
</div>
<% } %>

<% if (msg != null) { %>
<div class="alert alert-success d-flex align-items-start" role="alert">
  <i class="bi bi-info-circle-fill custom-alert-icon"></i>　　
  <div class="custom-alert-text">
    <%= msg %>
  </div>
</div>
<% } %>

<div id="client-validation-message-area"></div>

<form id="Form" action="<%= request.getContextPath() %>/BaseWorkGForm" method="post" onsubmit="return false;">
  <%-- 新規保存・エラー差し戻しに区分を引き継ぐ。更新時の正しい区分はServletがDBから取得する。 --%>
  <input type="hidden" name="workGroup" value="<%= isResinGroup ? "resin" : "rubber" %>">

<header>
    <ul> 
        <!-- loginUser分岐処理 -->
        <% if (loginUser != null) { %>
        <li class="contact"><c:out value="${loginUser.name}"/>:ﾛｸﾞｲﾝ中</li>
        <% } else { %>
        <li class="contact"><c:out value="localuser"/>:ﾛｸﾞｲﾝ中</li>
        <% } %>
        <!-- 翻訳ボタン：現場作業者向けに日本語/ベトナム語の表示を切り替える -->
        <li>
            <button type="button" class="btn btn-primary custom-btn" id="toggle-language-btn" onclick="toggleLanguage()">
                <i class="bi bi-translate"></i>
                <span class="translation-label">Dịch văn bản</span>
            </button>
        </li>
        <!-- 文字サイズ切替ボタン：現状を標準表示とし、必要な時だけフォーム項目を大きく表示する -->
        <li class="font-size-control-item">
            <button type="button" class="btn btn-secondary custom-btn" id="toggle-font-size-btn" onclick="toggleFormFontSize()">
                <i class="bi bi-fonts"></i>
                <span id="font_size_button_label">文字大</span>
            </button>
        </li>
    </ul>
</header>

<!-- ==================================================
     画面タイトル
================================================== -->
<h4 class="list-page-title" id="page_title">
    仕上げ日報 新規入力ﾌｫｰﾑ（<%= isResinGroup ? "樹脂G" : "ゴムG" %>）
</h4>
    
<!-- ==================================================
     右上固定ハンコ枠
================================================== -->
<div class="stamp-area">
    <div class="stamp-box">
        <div class="stamp-title" id="approver_stamp_title">承認</div>
        <div class="stamp-body">
            <!-- 承認ハンコは状態判定とDB保存に使う。既存カラム approver へ値を渡す。 -->
            <select class="stamp-select-input" id="approverstamp" name="approverstamp" onchange="changeStampSelect(this)">
                <%= approverStampOptions(loginUser, approver) %>
            </select>
            <div class="stamp-display" id="approverstamp_display"></div>

            <!-- DB保存用hidden。画面上の承認ハンコ選択値をJSでここへ同期する。 -->
            <input type="hidden" id="approver" name="approver" value="<%= escapeHtml(approver) %>">
        </div>
    </div>
</div>

<!-- ==================================================
     ① 基本情報
================================================== -->
<fieldset class="form-frame">
  <legend id="basicinfo_legend">① 基本情報</legend>

  <div class="frame-note" id="basicinfo_note">
    作業日・担当者・廃棄物分別など、日報の基本情報を入力します。
  </div>

  <input type="hidden" class="form-control" id="flag" name="flag" value="<%= flag == null || flag.equals("") ? "3" : flag %>">
  <input type="hidden" class="form-control" id="status" name="status" value="<%= status == null || status.equals("") ? "未完了" : status %>">
  <input type="hidden" id="saveMode" name="saveMode" value="">

  <div class="form-row">
    <div class="form-group col-sm-6">
      <label for="workperformancedate" class="required-label" id="workperformancedate_label"><b>作業実績日　:</b></label>
      <input type="date" class="form-control" id="workperformancedate" name="workperformancedate" value="<%= escapeHtml(workperformancedate) %>" required>
    </div>

    <div class="form-group col-sm-6">
      <%-- 樹脂Gは手配番号を任意とし、入力する場合の半角数字6桁制限は維持する。 --%>
      <label for="arrangementnumber" class="<%= isResinGroup ? "" : "required-label" %>" id="arrangementnumber_label"><b>手配番号　:</b></label>
      <input type="text"
             class="form-control"
             id="arrangementnumber"
             name="arrangementnumber"
             value="<%= escapeHtml(arrangementnumber) %>"
             maxlength="6"
             inputmode="numeric"
             pattern="[0-9]{6}"
             <%= isResinGroup ? "" : "required" %>>
    </div>
  </div>

  <!-- 日勤夜勤区分はdailyMoldingWorkと同じく日報単位の必須項目として扱う。 -->
  <div class="workinghours-field">
    <div class="workinghours-title">
      <span id="workinghours_label">昼夜勤区分:</span>
      <span class="workinghours-required" id="workinghours_required_label">【必須】</span>
    </div>
    <div class="workinghours-choice-box">
      <div class="form-check form-check-inline">
        <input type="radio" class="form-check-input" name="workinghours" id="workinghours_day" value="日勤" <%= "日勤".equals(workinghours) ? "checked" : "" %> required>
        <label class="form-check-label" for="workinghours_day" id="workinghours_day_label">日勤</label>
      </div>
      <div class="form-check form-check-inline">
        <input type="radio" class="form-check-input" name="workinghours" id="workinghours_night" value="夜勤" <%= "夜勤".equals(workinghours) ? "checked" : "" %> required>
        <label class="form-check-label" for="workinghours_night" id="workinghours_night_label">夜勤</label>
      </div>
    </div>
  </div>

  <div class="form-row">
    <div class="form-group col-sm-6">
      <label for="workmannumber" class="required-label" id="workmannumber_label"><b>作業担当者　:</b></label>
      <select class="form-control" id="workmannumber" name="workmannumber" required onchange="changeForm()">
        <%= userOptions(userinfolist, workmannumber) %>
      </select>
    </div>

    <div class="form-group col-sm-6">
      <label for="wastesorting" class="required-label" id="wastesorting_label"><b>廃棄物分別:</b></label>
      <select class="form-control" id="wastesorting" name="wastesorting" required onchange="changeForm()">
        <option value="" data-ja="選択してください" data-vi="Hãy lựa chọn">選択してください</option>
        <option value="分別済" data-ja="分別済" data-vi="Đã phân loại" <%= "分別済".equals(wastesorting) ? "selected" : "" %>>分別済</option>
        <option value="対象なし" data-ja="対象なし" data-vi="Không áp dụng" <%= "対象なし".equals(wastesorting) ? "selected" : "" %>>対象なし</option>
        <option value="未確認" data-ja="未確認" data-vi="Chưa xác nhận" <%= "未確認".equals(wastesorting) ? "selected" : "" %>>未確認</option>
      </select>
    </div>
  </div>
</fieldset>

<!-- ==================================================
     ② 仕上げ明細
================================================== -->
<fieldset class="form-frame">
  <legend id="finishing_legend">② 仕上げ明細</legend>

  <div class="frame-note" id="finishing_note">
    A～Fごとの作業内容、品番、品名、成形日、良品数、不良情報、仕上げ数、作業時間<%= isResinGroup ? "" : "、成形作業者" %>を入力します。
  </div>

  <div class="preparation-table-wrap">
    <table class="preparation-table finishing-report-table">

      <colgroup>
        <col class="col-side">
        <col class="finishing-col-partnumber">
        <col class="finishing-col-productname">
        <col class="finishing-col-date">
        <col class="finishing-col-quantity">
        <col class="finishing-col-quantity">
        <col class="finishing-col-defect">
        <col class="finishing-col-quantity">
        <col class="finishing-col-time">
        <% if (!isResinGroup) { %><col class="finishing-col-worker"><% } %>
      </colgroup>

      <!-- ==================================================
           見出し行：添付資料の作業日報（樹脂G）に合わせた横型帳票
           注意点：input/selectのnameはServlet側の配列取得に合わせて既存名を維持する
      ================================================== -->
      <tr class="preparation-header-row">
        <th class="preparation-side-title-header" id="workdetails_header">作業内容</th>
        <th class="preparation-col-header" id="partnumber_header">品番</th>
        <th class="preparation-col-header" id="productname_header">品名</th>
        <th class="preparation-col-header" id="moldingdate_header">成形日</th>
        <th class="preparation-col-header" id="goodquantity_header">良品数</th>
        <th class="preparation-col-header" id="totalnumberdefects_header">不良数</th>
        <th class="preparation-col-header" id="defectdetails_header">不良内容</th>
        <th class="preparation-col-header" id="total_header">仕上数</th>
        <th class="preparation-col-header" id="worktime_header">作業時間<br></th>
        <% if (!isResinGroup) { %><th class="preparation-col-header" id="worker_header">成形作業者</th><% } %>
      </tr>

      <!-- ==================================================
           A～F明細行
           目的：添付資料と同じく、1行に1つの作業内容をまとめて入力する
           注意：登録処理では同じnameの配列順でA～Fを復元するため、行順を変更しない
      ================================================== -->
      <% for (int i = 0; i < finishingLabels.length; i++) { %>
        <tr>
          <th class="side-title">
            <input type="hidden" name="finishingcolumnlabel" value="<%= finishingLabels[i] %>">
            <select class="form-control table-input workdetails-select"
                    name="workdetails"
                    aria-label="<%= finishingLabels[i] %> 作業内容"
                    onchange="updateConditionalRequired(); changeForm()">
              <%= workDetailsOptionsHtml(workdetailsValue[i], isResinGroup) %>
            </select>
          </th>

          <!-- 品番：製品情報マスタから選択し、品名候補の取得に使用する -->
          <td class="finishing-partnumber-cell">
            <!--
              品番検索：保存対象は下のselectのみ。入力文字は候補の前方一致絞り込みにだけ使用する。
              name属性を付けないことで、Servlet側のrequest.getParameterValues("partnumber")の配列順を変えない。
              data-indexはA～F行の位置を表し、同じindexの品番select・品名select・明細入力と対応させる。
            -->
            <input type="text" class="form-control table-input partnumber-search-input"
                   data-index="<%= i %>"
                   placeholder="品番頭文字"
                   oninput="filterPartnumberOptions(<%= i %>);"
                   aria-label="<%= finishingLabels[i] %> 品番頭文字検索">
            <!--
              既存仕様維持：品番のDB登録値は従来通り、このselectのname="partnumber"から送信する。
              onchangeでは検索欄へ選択値を反映し、続けて品番に紐づく品名候補をAjaxで再取得する。
            -->
            <select class="form-control table-input finishing-partnumber"
                    name="partnumber"
                    data-index="<%= i %>"
                    onchange="syncPartnumberSearchInput(<%= i %>); changePartnumber(<%= i %>); updateConditionalRequired();">
              <option value="" data-ja="品番を選択" data-vi="Chọn mã sản phẩm">品番を選択</option>
              <%
                for (BaseWorkInfo productcomponentinfo : partnumberList) {
                    String optionPartnumber = productcomponentinfo.getPartnumber() == null ? "" : productcomponentinfo.getPartnumber();
              %>
                <option value="<%= escapeHtml(optionPartnumber) %>"
                  <%= optionPartnumber.equals(partnumberValue[i]) ? "selected" : "" %>>
                  <%= escapeHtml(optionPartnumber) %>
                </option>
              <%
                }
              %>
            </select>
          </td>

          <!-- 品名：品番選択後にAjaxで候補を差し替える -->
          <td>
            <select class="form-control table-input finishing-productname"
                    name="productname"
                    data-index="<%= i %>"
                    data-selected="<%= escapeHtml(productnameValue[i]) %>"
                    onchange="updateConditionalRequired(); changeForm()">
              <option value="" data-ja="品名を選択" data-vi="Chọn tên sản phẩm">品名を選択</option>
              <% if (!productnameValue[i].equals("")) { %>
                <option value="<%= escapeHtml(productnameValue[i]) %>" selected>
                  <%= escapeHtml(productnameValue[i]) %>
                </option>
              <% } %>
            </select>
          </td>

          <!-- 成形日：MySQL登録前にServlet側でyyyy-MM-dd形式として扱う -->
          <td>
            <input type="date" class="form-control table-input"
                   name="moldingdate"
                   value="<%= escapeHtml(moldingdateValue[i]) %>"
                   onchange="updateConditionalRequired(); changeForm()">
          </td>

          <!-- 良品数：半角数字のみ入力させ、登録前にServlet側でも数値化する -->
          <td>
            <input type="number" class="form-control table-input"
                   name="goodquantity"
                   value="<%= goodquantityValue[i] %>"
                   placeholder="良品数"
                   oninput="validateNumberInput(this); calculateTotalDefects(); updateConditionalRequired();"
                   onchange="updateConditionalRequired(); changeForm()">
          </td>

          <!-- 不良数合計：不良内容内の不良数1～6を自動集計する -->
          <td>
            <input type="number" class="form-control table-input total-defect-input"
                   name="totalnumberdefects"
                   value="<%= totalnumberdefectsValue[i] %>"
                   placeholder="自動計算"
                   readonly>
          </td>

          <!-- 不良内容：PDFの不良内容欄に相当。コードと数量を最大6件まで登録する -->
          <td class="finishing-defect-cell">
            <div class="finishing-defect-grid">
              <div class="finishing-defect-pair">
                <div class="defect-pair-label translate-data-label" data-ja="不良項目1" data-vi="Lỗi 1">不良項目1</div>
                <select class="form-control table-input"
                        name="defectclassificationcode1"
                        aria-label="<%= finishingLabels[i] %> 不良コード1"
                        onchange="updateConditionalRequired(); changeForm()">
                  <%= defectOptionsHtml(defectOptions, defectclassificationcode1Value[i]) %>
                </select>
                <div class="defect-pair-label defect-count-label translate-data-label" data-ja="数量1" data-vi="Số lượng 1">数量1</div>
                <input type="number" class="form-control table-input defect-number-input"
                       name="numberdefects1"
                       value="<%= numberdefects1Value[i] %>"
                       aria-label="<%= finishingLabels[i] %> 不良数1"
                       oninput="validateNumberInput(this); calculateTotalDefects(); updateConditionalRequired();"
                       onchange="updateConditionalRequired(); changeForm()">
              </div>

              <div class="finishing-defect-pair">
                <div class="defect-pair-label translate-data-label" data-ja="不良項目2" data-vi="Lỗi 2">不良項目2</div>
                <select class="form-control table-input"
                        name="defectclassificationcode2"
                        aria-label="<%= finishingLabels[i] %> 不良コード2"
                        onchange="updateConditionalRequired(); changeForm()">
                  <%= defectOptionsHtml(defectOptions, defectclassificationcode2Value[i]) %>
                </select>
                <div class="defect-pair-label defect-count-label translate-data-label" data-ja="数量2" data-vi="Số lượng 2">数量2</div>
                <input type="number" class="form-control table-input defect-number-input"
                       name="numberdefects2"
                       value="<%= numberdefects2Value[i] %>"
                       aria-label="<%= finishingLabels[i] %> 不良数2"
                       oninput="validateNumberInput(this); calculateTotalDefects(); updateConditionalRequired();"
                       onchange="updateConditionalRequired(); changeForm()">
              </div>

              <div class="finishing-defect-pair">
                <div class="defect-pair-label translate-data-label" data-ja="不良項目3" data-vi="Lỗi 3">不良項目3</div>
                <select class="form-control table-input"
                        name="defectclassificationcode3"
                        aria-label="<%= finishingLabels[i] %> 不良コード3"
                        onchange="updateConditionalRequired(); changeForm()">
                  <%= defectOptionsHtml(defectOptions, defectclassificationcode3Value[i]) %>
                </select>
                <div class="defect-pair-label defect-count-label translate-data-label" data-ja="数量3" data-vi="Số lượng 3">数量3</div>
                <input type="number" class="form-control table-input defect-number-input"
                       name="numberdefects3"
                       value="<%= numberdefects3Value[i] %>"
                       aria-label="<%= finishingLabels[i] %> 不良数3"
                       oninput="validateNumberInput(this); calculateTotalDefects(); updateConditionalRequired();"
                       onchange="updateConditionalRequired(); changeForm()">
              </div>

              <div class="finishing-defect-pair">
                <div class="defect-pair-label translate-data-label" data-ja="不良項目4" data-vi="Lỗi 4">不良項目4</div>
                <select class="form-control table-input"
                        name="defectclassificationcode4"
                        aria-label="<%= finishingLabels[i] %> 不良コード4"
                        onchange="updateConditionalRequired(); changeForm()">
                  <%= defectOptionsHtml(defectOptions, defectclassificationcode4Value[i]) %>
                </select>
                <div class="defect-pair-label defect-count-label translate-data-label" data-ja="数量4" data-vi="Số lượng 4">数量4</div>
                <input type="number" class="form-control table-input defect-number-input"
                       name="numberdefects4"
                       value="<%= numberdefects4Value[i] %>"
                       aria-label="<%= finishingLabels[i] %> 不良数4"
                       oninput="validateNumberInput(this); calculateTotalDefects(); updateConditionalRequired();"
                       onchange="updateConditionalRequired(); changeForm()">
              </div>

              <div class="finishing-defect-pair">
                <div class="defect-pair-label translate-data-label" data-ja="不良項目5" data-vi="Lỗi 5">不良項目5</div>
                <select class="form-control table-input"
                        name="defectclassificationcode5"
                        aria-label="<%= finishingLabels[i] %> 不良コード5"
                        onchange="updateConditionalRequired(); changeForm()">
                  <%= defectOptionsHtml(defectOptions, defectclassificationcode5Value[i]) %>
                </select>
                <div class="defect-pair-label defect-count-label translate-data-label" data-ja="数量5" data-vi="Số lượng 5">数量5</div>
                <input type="number" class="form-control table-input defect-number-input"
                       name="numberdefects5"
                       value="<%= numberdefects5Value[i] %>"
                       aria-label="<%= finishingLabels[i] %> 不良数5"
                       oninput="validateNumberInput(this); calculateTotalDefects(); updateConditionalRequired();"
                       onchange="updateConditionalRequired(); changeForm()">
              </div>

              <div class="finishing-defect-pair">
                <div class="defect-pair-label translate-data-label" data-ja="不良項目6" data-vi="Lỗi 6">不良項目6</div>
                <select class="form-control table-input"
                        name="defectclassificationcode6"
                        aria-label="<%= finishingLabels[i] %> 不良コード6"
                        onchange="updateConditionalRequired(); changeForm()">
                  <%= defectOptionsHtml(defectOptions, defectclassificationcode6Value[i]) %>
                </select>
                <div class="defect-pair-label defect-count-label translate-data-label" data-ja="数量6" data-vi="Số lượng 6">数量6</div>
                <input type="number" class="form-control table-input defect-number-input"
                       name="numberdefects6"
                       value="<%= numberdefects6Value[i] %>"
                       aria-label="<%= finishingLabels[i] %> 不良数6"
                       oninput="validateNumberInput(this); calculateTotalDefects(); updateConditionalRequired();"
                       onchange="updateConditionalRequired(); changeForm()">
              </div>
            </div>
          </td>

          <!-- 仕上数：良品数＋不良数合計から自動計算するため、手入力は不可にする -->
          <td>
            <input type="number" class="form-control table-input total-finish-input"
                   name="total"
                   value="<%= totalValue[i] %>"
                   placeholder="自動計算"
                   readonly>
          </td>

          <!-- 作業時間：時間単位の小数入力。Servlet側でfloatへ変換する -->
          <td>
            <input type="number" step="0.01" class="form-control table-input"
                   name="worktime"
                   value="<%= worktimeValue[i] %>"
                   placeholder="時間"
                   oninput="validateNumberInput(this); updateConditionalRequired();"
                   onchange="updateConditionalRequired(); changeForm()">
          </td>
          
          <%-- 成形作業者はゴムGのみ表示し、同じA～F行に入力がある場合は必須とする。 --%>
          <% if (!isResinGroup) { %>
          <td>
            <select class="form-control table-input"
                    name="worker"
                    onchange="updateConditionalRequired(); changeForm()">
              <%= userOptions(userinfolist, workerValue[i]) %>
            </select>
          </td>
          <% } %>
          
        </tr>
      <% } %>

    </table>
  </div>
</fieldset>

<!-- ==================================================
     作業内容記号説明
     --------------------------------------------------
     PDF帳票に記載されている作業内容記号を、登録前に確認できるようにする。
================================================== -->
<div class="workdetails-code-note">
  <span id="workdetails_code_note">
    ※作業内容記号　A：磨き　B：ﾊﾞﾘ取り　C：検査<%= isResinGroup ? "" : "　'C：検査後ﾁｪｯｸ　B＋C：ﾑﾗ,ﾃｶﾘ検査" %>　D：詰め替え<%= isResinGroup ? "　E：ｼｰﾙ貼り　F：梱包　G：印刷　H：ｲﾝｻｰﾄ　I：ｱｳﾄｻｰﾄ　J：ｱﾆｰﾙ　K：組付け　L：選別　M：ﾀﾞﾌﾞﾙﾁｪｯｸ　N：手直し" : "" %>
  </span>
</div>

<!-- ==================================================
     ボタン
================================================== -->
<div class="button-area">

  <% if (id == null || id.equals("") || "一時保存".equals(status)) { %>
    <button type="button" class="btn btn-draft" name="saveMode" value="draft" formnovalidate onclick="submitDraft(event)">
        <span id="draft_button_label">一時保存</span>
    </button>
  <% } %>

  <button type="button" class="btn btn-primary custom-btn" id="registration" onclick="submitForm(event)">
    <span id="registration_label"><%= id == null || id.equals("") ? "登録" : "更新" %></span>
  </button>

</div>

<% if (id != null && !id.equals("")) { %>
  <input type="hidden" name="id" value="<%= id %>">
<% } %>

<footer class="mt-5">
    <ul class="d-flex justify-content-between align-items-center">
        <li><a id="back_link_label" href="<%= request.getContextPath() %>/BaseWorkGList">戻る</a></li>
    </ul>
</footer>

</form>
</div>

<script>
/* ==================================================
   翻訳機能：日本語 / ベトナム語切替
   --------------------------------------------------
   dailyMoldingWork と同じく画面内の表示文字をボタンで切り替える。
   DB登録値、name属性、Servlet連携は変更しない。
================================================== */
let currentLanguage = "ja";
let currentClientErrorType = "required";
const REQUIRED_INPUT_MESSAGE_JA = "未記入の項目があります。必須項目を確認してください。";
const REQUIRED_INPUT_MESSAGE_VI = "Có mục chưa nhập. Hãy kiểm tra các mục bắt buộc.";

const translationMap = {
    page_title: { ja: "仕上げ日報 新規入力ﾌｫｰﾑ（<%= isResinGroup ? "樹脂G" : "ゴムG" %>）", vi: "Biểu mẫu nhập mới báo cáo hoàn thiện" },
    approver_stamp_title: { ja: "承認", vi: "Phê duyệt" },
    basicinfo_legend: { ja: "① 基本情報", vi: "① Thông tin cơ bản" },
    basicinfo_note: {
        ja: "作業日・担当者・廃棄物分別など、日報の基本情報を入力します。",
        vi: "Nhập thông tin cơ bản của báo cáo như ngày làm, người phụ trách và phân loại rác."
    },
    workperformancedate_label: { ja: "作業実績日　:", vi: "Ngày làm:" },
    arrangementnumber_label: { ja: "手配番号　:", vi: "Số chỉ thị:" },
    workinghours_label: { ja: "昼夜勤区分:", vi: "Ca ngày / ca đêm:" },
    workinghours_required_label: { ja: "【必須】", vi: "[Bắt buộc]" },
    workinghours_day_label: { ja: "日勤", vi: "Ca ngày" },
    workinghours_night_label: { ja: "夜勤", vi: "Ca đêm" },
    workmannumber_label: { ja: "作業担当者　:", vi: "Người phụ trách:" },
    wastesorting_label: { ja: "廃棄物分別:", vi: "Phân loại rác:" },
    finishing_legend: { ja: "② 仕上げ明細", vi: "② Chi tiết hoàn thiện" },
    finishing_note: {
        ja: "A～Fごとの作業内容、品番、品名、成形日、良品数、不良情報、仕上げ数、作業時間<%= isResinGroup ? "" : "、成形作業者" %>を入力します。",
        vi: "Nhập nội dung công việc A-F, <%= isResinGroup ? "" : "người làm, " %>mã sản phẩm, tên sản phẩm, ngày ép, số hàng tốt, lỗi, số hoàn thiện và thời gian làm việc."
    },
    workdetails_code_note: {
        ja: "※作業内容記号　A：磨き　B：ﾊﾞﾘ取り　C：検査<%= isResinGroup ? "" : "　'C：検査後ﾁｪｯｸ　B＋C：ﾑﾗ,ﾃｶﾘ検査" %>　D：詰め替え<%= isResinGroup ? "　E：ｼｰﾙ貼り　F：梱包　G：印刷　H：ｲﾝｻｰﾄ　I：ｱｳﾄｻｰﾄ　J：ｱﾆｰﾙ　K：組付け　L：選別　M：ﾀﾞﾌﾞﾙﾁｪｯｸ　N：手直し" : "" %>",
        vi: "※Ký hiệu nội dung công việc  A: Mài  B: Bạt nhựa thừa  C: Kiểm tra<%= isResinGroup ? "" : "  'C: Kiểm tra sau kiểm tra  B+C: Kiểm tra không đều, bóng" %>  D: Đổi thùng<%= isResinGroup ? "  E: Dán nhãn  F: Đóng gói  G: In  H: Insert  I: Outsert  J: Ủ nhiệt  K: Lắp ráp  L: Phân loại  M: Kiểm tra lần hai  N: Sửa lại" : "" %>"
    },
    workdetails_header: { ja: "作業内容", vi: "Nội dung<br>làm việc" },
    worker_header: { ja: "成形作業者", vi: "Người làm" },
    partnumber_header: { ja: "品番", vi: "Mã sản phẩm" },
    productname_header: { ja: "品名", vi: "Tên sản phẩm" },
    moldingdate_header: { ja: "成形日", vi: "Ngày ép" },
    goodquantity_header: { ja: "良品数", vi: "Số hàng tốt" },
    totalnumberdefects_header: { ja: "不良数", vi: "Số lỗi" },
    defectdetails_header: { ja: "不良内容", vi: "Nội dung lỗi" },
    total_header: { ja: "仕上数", vi: "Số hoàn thiện" },
    worktime_header: { ja: "作業時間<br>(hr.)", vi: "Thời gian<br>(hr.)" },
    draft_button_label: { ja: "一時保存", vi: "Lưu tạm" },
    font_size_button_label: { ja: "文字大", vi: "Chữ lớn" },
    registration_label: {
        ja: "<%= id == null || id.equals("") ? "登録" : "更新" %>",
        vi: "<%= id == null || id.equals("") ? "Đăng kí" : "Cập nhật" %>"
    },
    back_link_label: { ja: "戻る", vi: "Quay lại" }
};

const placeholderTranslationMap = [
    { selector: ".partnumber-search-input", ja: "品番頭文字", vi: "Ký tự đầu mã" },
    { selector: "input[name='goodquantity']", ja: "良品数", vi: "Số hàng tốt" },
    { selector: "input[name='totalnumberdefects']", ja: "自動計算", vi: "Tự động tính" },
    { selector: "input[name='total']", ja: "仕上数", vi: "Số hoàn thiện" },
    { selector: "input[name='worktime']", ja: "時間", vi: "Thời gian" }
];

// 指定IDの固定表示文言を翻訳する。innerHTMLを使うのは、見出し内の改行や必須表示を維持するため。
function setTranslatedHtml(id, language) {
    const element = document.getElementById(id);
    const translation = translationMap[id];

    if (!element || !translation) {
        return;
    }

    element.innerHTML = translation[language];
}

function updateOptionLabels(language) {
    // selectのvalueはDB登録値として維持し、表示文字だけを翻訳する。
    document.querySelectorAll("option[data-ja][data-vi]").forEach(function(option) {
        option.textContent = option.getAttribute("data-" + language);
    });
    // 言語切替時も、未選択の案内と選択済みの記号表示を同期する。
    document.querySelectorAll(".workdetails-select").forEach(updateWorkDetailsCode);
}

// ネイティブselectの候補は作業名付きのまま保ち、閉じた欄だけ記号を重ねて表示する。
// 候補テキストを開閉時に書き換えないため、タッチ・キーボード操作でも作業名を確認できる。
function updateWorkDetailsCode(select) {
    const label = select.parentElement.querySelector(".workdetails-selected-code");
    // 初期化前は表示専用spanがないため、通常のselect表示をそのまま使用する。
    if (!label) {
        return;
    }
    const option = select.options[select.selectedIndex];
    // 保存値の「記号:作業名」から記号だけを表示する。未選択時は現在の言語の案内を使う。
    label.textContent = select.value ? select.value.split(":")[0] : (option ? option.textContent : "");
}

// 表示専用の記号は送信せず、既存selectのname・value・必須チェックを維持する。
function initializeWorkDetailsCodes() {
    document.querySelectorAll(".workdetails-select").forEach(function(select) {
        // 再初期化でラッパーやイベントが二重登録され、表示がずれることを防ぐ。
        if (select.parentElement.classList.contains("workdetails-picker")) {
            return;
        }
        const wrapper = document.createElement("span");
        wrapper.className = "workdetails-picker";
        select.parentNode.insertBefore(wrapper, select);
        wrapper.appendChild(select);
        const label = document.createElement("span");
        label.className = "workdetails-selected-code";
        // 読み上げ対象は元のselectに集約し、重ねた記号を重複して読み上げさせない。
        label.setAttribute("aria-hidden", "true");
        wrapper.appendChild(label);
        // マウス・タッチでの確定とキーボードの選択変更のどちらでも表示を同期する。
        select.addEventListener("change", function() {
            updateWorkDetailsCode(select);
        });
        select.addEventListener("input", function() {
            updateWorkDetailsCode(select);
        });
        updateWorkDetailsCode(select);
    });
    const form = document.getElementById("Form");
    // resetの既定処理で選択値が戻った後に表示を同期する。
    if (form) {
        form.addEventListener("reset", function() {
            setTimeout(function() {
                document.querySelectorAll(".workdetails-select").forEach(updateWorkDetailsCode);
            }, 0);
        });
    }
}

function updateDataLabels(language) {
    // 固定ラベルはdata-ja/data-viで表示だけ切り替え、登録値には影響させない。
    document.querySelectorAll(".translate-data-label[data-ja][data-vi]").forEach(function(element) {
        element.textContent = element.getAttribute("data-" + language);
    });
}

function updatePlaceholders(language) {
    // 入力欄の案内文だけを切り替える。入力済みの値には影響させない。
    placeholderTranslationMap.forEach(function(item) {
        document.querySelectorAll(item.selector).forEach(function(element) {
            element.placeholder = item[language];
        });
    });
}

// フォーム内の固定文言、選択肢、placeholderをまとめて切り替える。
function applyLanguage(language) {
    Object.keys(translationMap).forEach(function(id) {
        setTranslatedHtml(id, language);
    });

    updateOptionLabels(language);
    updateDataLabels(language);
    updatePlaceholders(language);

    const toggleBtnLabel = document.querySelector("#toggle-language-btn .translation-label");
    if (toggleBtnLabel) {
        toggleBtnLabel.textContent = language === "ja" ? "Dịch văn bản" : "翻訳";
    }

    updateFontSizeButtonLabel();

    document.querySelectorAll(".required-label").forEach(function(label) {
        label.classList.toggle("required-label_vn", language === "vi");
    });

    const clientError = document.getElementById("client-validation-error");
    if (clientError && clientError.style.display !== "none") {
        setClientValidationErrorContent(clientError, getCurrentClientErrorMessage());
    }
}

// 翻訳ボタン押下時に日本語/ベトナム語を交互に切り替える。
function toggleLanguage() {
    currentLanguage = currentLanguage === "ja" ? "vi" : "ja";
    applyLanguage(currentLanguage);
}

// ------------------------------------------------------------
// 処理概要：仕上げ日報フォームの項目文字サイズを切り替える
// 目的　　：タブレット端末で文字が小さい場合に、入力項目だけを約1.3倍で確認しやすくする
// 注意点　：現状表示をデフォルトとし、DB登録値・name属性・Servlet連携には影響させない
// ------------------------------------------------------------
function toggleFormFontSize() {
    const form = document.getElementById("Form");

    if (!form) {
        return;
    }

    form.classList.toggle("form-font-large");
    updateFontSizeButtonLabel();
}

// 文字サイズ状態に合わせてボタン文言を更新し、現在の状態を現場作業者が判断できるようにする。
function updateFontSizeButtonLabel() {
    const form = document.getElementById("Form");
    const label = document.getElementById("font_size_button_label");

    if (!form || !label) {
        return;
    }

    const isLarge = form.classList.contains("form-font-large");

    if (currentLanguage === "vi") {
        label.textContent = isLarge ? "Chữ thường" : "Chữ lớn";
    } else {
        label.textContent = isLarge ? "文字標準" : "文字大";
    }
}

/* ==================================================
   メッセージ非表示
================================================== */
const forms = document.getElementsByClassName("form-control");
const alerts = document.getElementsByClassName("alert");
const mainForm = document.getElementById("Form");

if (mainForm) {
    mainForm.addEventListener("keydown", function(event) {
        const target = event.target;
        const tagName = target && target.tagName ? target.tagName.toLowerCase() : "";

        // 入力中のEnterキーではフォーム送信しない。
        // 保存処理は一時保存ボタン、または登録/更新ボタン押下時のみ実行する。
        if (event.key === "Enter" && tagName !== "textarea") {
            event.preventDefault();
        }
    });
}

for (let i = 0; i < forms.length; i++) {
    forms[i].addEventListener("focus", () => {
        for (let j = 0; j < alerts.length; j++) {
            alerts[j].style.display = "none";
        }
    });
}


/* ==================================================
   入力値正規化
================================================== */
function normalizeFormValue(value) {
    // 入力値共通：全角英数字・全角スペース・危険文字を登録前に整える。
    if (!value) {
        return "";
    }

    return value
            .replace(/[！-～]/g, function(s) {
                return String.fromCharCode(s.charCodeAt(0) - 0xFEE0);
            })
            .replace(/　/g, " ")
            .replace(/[<>]/g, "")
            .trim();
}

function normalizeFormInputs(form) {
    // 登録直前にフォーム全体を正規化し、サーバーへ送る値を最終整形する。
    const elements = form.querySelectorAll("input[type='text'], input[type='number'], textarea");

    elements.forEach(function(element) {
        element.value = normalizeFormValue(element.value);
    });
}

function validateNumberInput(input) {
    // 数値項目はマイナスや小数表記ゆれを避けるため、0以上の数値にそろえる。
    if (!input) {
        return;
    }

    if (input.value === "") {
        return;
    }

    const value = Number(input.value);

    if (isNaN(value) || value < 0) {
        input.value = "";
    }
}

function getIndexedField(name, index) {
    // 同じnameを持つA～F行の入力欄から、対象行の項目を取得する。
    const elements = document.getElementsByName(name);
    return elements && elements.length > index ? elements[index] : null;
}

function setRequiredState(element, required, message, showError) {
    // 条件付き必須項目は、画面側のrequired属性と独自メッセージを同時に更新する。
    if (!element) {
        return true;
    }

    element.required = required;

    if (required && normalizeFormValue(element.value) === "") {
        element.setCustomValidity(getClientRequiredMessage());
        if (showError) {
            element.classList.add("conditional-required-error");
            element.classList.add("input-required-error");
        }
        return false;
    }

    element.setCustomValidity("");
    element.classList.remove("conditional-required-error");
    element.classList.remove("input-required-error");
    return true;
}

function setPositiveNumberRequiredState(element, required, message, showError) {
    // 作業時間は作業内容記号がある場合、空欄だけでなく0以下も登録不可にする。
    if (!element) {
        return true;
    }

    element.required = required;

    if (!required) {
        element.setCustomValidity("");
        element.classList.remove("conditional-required-error");
        element.classList.remove("input-required-error");
        return true;
    }

    const value = normalizeFormValue(element.value);
    const numberValue = Number(value);

    if (value === "") {
        element.setCustomValidity(getClientRequiredMessage());
        if (showError) {
            element.classList.add("conditional-required-error");
            element.classList.add("input-required-error");
        }
        return false;
    }

    if (isNaN(numberValue) || numberValue <= 0) {
        element.setCustomValidity(message);
        if (showError) {
            element.classList.add("conditional-required-error");
            element.classList.add("input-required-error");
        }
        return false;
    }

    element.setCustomValidity("");
    element.classList.remove("conditional-required-error");
    element.classList.remove("input-required-error");
    return true;
}

function markInvalidRequiredInputs(form) {
    // ------------------------------------------------------------
    // 処理概要：入力漏れ項目を赤字・赤枠で表示する
    // 目的　　：HTML標準の吹き出しだけに頼らず、現場で未入力箇所を目視確認しやすくする
    // 注意点　：値が入力済み、または条件付き必須が解除された項目は赤表示を外す
    // ------------------------------------------------------------
    const controls = form.querySelectorAll("input, select, textarea");

    controls.forEach(function(control) {
        if (isRequiredControlEmpty(control)) {
            control.setCustomValidity(getClientRequiredMessage());
        } else if (!control.classList.contains("conditional-required-error") && control.dataset.duplicateError !== "true") {
            control.setCustomValidity("");
        }

        if (!control.checkValidity()) {
            control.classList.add("input-required-error");
            return;
        }

        if (!control.classList.contains("conditional-required-error")) {
            control.classList.remove("input-required-error");
        }
    });
}

function normalizeArrangementNumberInput(input) {
    // ------------------------------------------------------------
    // 処理概要：手配番号を半角数字のみ・最大6桁へ整える
    // 目的　　：キー入力、貼り付け、IME確定で混入した英字・記号・空白・全角文字を除去する
    // 注意点　：先頭の0は数値変換せず文字列のまま保持し、7桁目以降だけを切り捨てる
    // ------------------------------------------------------------
    if (!input) {
        return true;
    }

    const value = String(input.value || "").replace(/[^0-9]/g, "").slice(0, 6);

    input.value = value;
    return value;
}

function validateArrangementNumber() {
    // ------------------------------------------------------------
    // 処理概要：通常の登録・更新前に手配番号が半角数字6桁か確認する
    // 目的　　：ブラウザー標準の必須チェックより先に、指定メッセージと対象欄を明示する
    // 注意点　：一時保存はこの関数を通さず、空欄または入力途中の1～5桁を許可する
    // ------------------------------------------------------------
    const input = document.getElementById("arrangementnumber");

    if (!input) {
        return true;
    }

    const value = input.value;
    // 樹脂Gはrequiredを付けない。空欄を許可しても、入力済みの番号は必ず6桁で確認する。
    const isValid = (!input.required && value === "") || /^\d{6}$/.test(value);
    const message = "手配番号は6桁の数字で入力してください。";

    if (!isValid) {
        input.setCustomValidity(message);
        input.classList.add("input-required-error");
        alert(message);
        input.focus();
        return false;
    }

    input.setCustomValidity("");
    input.classList.remove("input-required-error");
    return true;
}

function isRequiredControlEmpty(control) {
    // required項目の未入力判定を共通化する。radioは同じname内で1つも選択されていない場合を未入力とする。
    if (!control || !control.required) {
        return false;
    }

    if (control.type === "radio") {
        const form = control.form;
        const group = form ? form.querySelectorAll("input[type='radio'][name='" + control.name + "']") : [];

        for (let i = 0; i < group.length; i++) {
            if (group[i].checked) {
                return false;
            }
        }

        return true;
    }

    return normalizeFormValue(control.value) === "";
}

function validateConditionalRequired(showError) {
    // ------------------------------------------------------------
    // 処理概要：仕上げ明細の条件付き必須チェックを行う
    // 目的　　：A～F行の一部だけ入力した状態での登録漏れを防止する
    // 処理内容：作業内容記号・品番・品名・成形日・良品数・仕上数・作業時間・不良内容のいずれかが入った行は全項目を必須にする
    // ------------------------------------------------------------
    let isValid = true;
    const labels = ["A", "B", "C", "D", "E", "F"];

    for (let i = 0; i < labels.length; i++) {
        const workdetails = getIndexedField("workdetails", i);
        const worker = getIndexedField("worker", i);
        const partnumber = getIndexedField("partnumber", i);
        const productname = getIndexedField("productname", i);
        const moldingdate = getIndexedField("moldingdate", i);
        const goodquantity = getIndexedField("goodquantity", i);
        const total = getIndexedField("total", i);
        const worktime = getIndexedField("worktime", i);
        let hasDefectCodeInput = false;
        let hasDefectCountInput = false;

        for (let defectIndex = 1; defectIndex <= 6; defectIndex++) {
            const defectCode = getIndexedField("defectclassificationcode" + defectIndex, i);
            const defectCount = getIndexedField("numberdefects" + defectIndex, i);

            if (defectCode && normalizeFormValue(defectCode.value) !== "") {
                hasDefectCodeInput = true;
            }

            // 不良数量は0も有効な入力として扱うため、空欄かどうかだけで判定する。
            if (defectCount && normalizeFormValue(defectCount.value) !== "") {
                hasDefectCountInput = true;
            }
        }

        const hasRowInput =
                normalizeFormValue(workdetails ? workdetails.value : "") !== ""
                || normalizeFormValue(worker ? worker.value : "") !== ""
                || normalizeFormValue(partnumber ? partnumber.value : "") !== ""
                || normalizeFormValue(productname ? productname.value : "") !== ""
                || normalizeFormValue(moldingdate ? moldingdate.value : "") !== ""
                || normalizeFormValue(goodquantity ? goodquantity.value : "") !== ""
                || normalizeFormValue(total ? total.value : "") !== ""
                || normalizeFormValue(worktime ? worktime.value : "") !== ""
                || hasDefectCodeInput
                || hasDefectCountInput;

        const requiredMessage = labels[i] + "行：この行に入力があるため、作業内容・品番・品名・成形日・良品数・仕上数・作業時間<%= isResinGroup ? "" : "・成形作業者" %>は必須です。";
        const worktimeMessage = labels[i] + "行：作業時間は0より大きい値を入力してください。";

        isValid = setRequiredState(workdetails, hasRowInput, requiredMessage, showError) && isValid;
        isValid = setRequiredState(worker, hasRowInput, requiredMessage, showError) && isValid;
        isValid = setRequiredState(partnumber, hasRowInput, requiredMessage, showError) && isValid;
        isValid = setRequiredState(productname, hasRowInput, requiredMessage, showError) && isValid;
        isValid = setRequiredState(moldingdate, hasRowInput, requiredMessage, showError) && isValid;
        isValid = setRequiredState(goodquantity, hasRowInput, requiredMessage, showError) && isValid;
        isValid = setRequiredState(total, hasRowInput, requiredMessage, showError) && isValid;
        isValid = setPositiveNumberRequiredState(worktime, hasRowInput, worktimeMessage, showError) && isValid;

        for (let defectIndex = 1; defectIndex <= 6; defectIndex++) {
            const defectCode = getIndexedField("defectclassificationcode" + defectIndex, i);
            const defectCount = getIndexedField("numberdefects" + defectIndex, i);
            const hasDefectCode = defectCode && normalizeFormValue(defectCode.value) !== "";
            const defectMessage = labels[i] + "行：不良項目" + defectIndex + "が選択されているため、数量は必須です。";

            isValid = setRequiredState(defectCount, hasDefectCode, defectMessage, showError) && isValid;
        }
    }

    return isValid;
}

function updateConditionalRequired() {
    // 入力途中でも必須状態を更新し、どの欄が必要かを画面上で分かるようにする。
    validateConditionalRequired(document.body.classList.contains("has-input-error"));
}

function getDefectCodeFieldsByRow(rowIndex) {
    // A～F各行の不良項目1～6を取得する。同じ行内だけで重複判定する。
    const fields = [];

    for (let defectIndex = 1; defectIndex <= 6; defectIndex++) {
        const field = getIndexedField("defectclassificationcode" + defectIndex, rowIndex);

        if (field) {
            fields.push(field);
        }
    }

    return fields;
}

function clearDuplicateDefectErrors() {
    // 不良分類コードの重複エラー表示だけを解除する。必須エラーは別処理で管理する。
    for (let rowIndex = 0; rowIndex < 6; rowIndex++) {
        getDefectCodeFieldsByRow(rowIndex).forEach(function(field) {
            field.classList.remove("input-required-error");

            if (field.dataset.duplicateError === "true") {
                field.setCustomValidity("");
                delete field.dataset.duplicateError;
            }
        });
    }
}

function validateDuplicateDefectCodes(showError) {
    // ------------------------------------------------------------
    // 処理概要：作業内容項目ごとの不良分類コード重複を確認する
    // 目的　　：同じA～F行の不良項目1～6で同一コードを複数選択する登録ミスを防止する
    // 注意点　：空欄は未選択として扱い、別行の同一コードは許可する
    // ------------------------------------------------------------
    let isValid = true;

    clearDuplicateDefectErrors();

    for (let rowIndex = 0; rowIndex < 6; rowIndex++) {
        const selectedMap = {};

        getDefectCodeFieldsByRow(rowIndex).forEach(function(field) {
            const value = normalizeFormValue(field.value);

            if (value === "") {
                return;
            }

            if (!selectedMap[value]) {
                selectedMap[value] = [];
            }

            selectedMap[value].push(field);
        });

        Object.keys(selectedMap).forEach(function(code) {
            if (selectedMap[code].length <= 1) {
                return;
            }

            isValid = false;

            selectedMap[code].forEach(function(field) {
                field.dataset.duplicateError = "true";
                field.setCustomValidity(getDuplicateDefectCodeMessage());

                if (showError) {
                    field.classList.add("input-required-error");
                }
            });
        });
    }

    if (!isValid && showError) {
        showClientValidationError(getDuplicateDefectCodeMessage(), "duplicateDefect");
    }

    if (isValid && currentClientErrorType === "duplicateDefect") {
        const errorElement = document.getElementById("client-validation-error");

        if (errorElement) {
            errorElement.style.display = "none";
        }
    }

    return isValid;
}

function setClientValidationErrorContent(errorElement, message) {
    // dailyMoldingWorkと同じく、アイコンと文言を分けて上部メッセージを表示する。
    errorElement.innerHTML =
            '<i class="bi bi-info-circle-fill custom-alert-icon"></i>' +
            '<div class="custom-alert-text"></div>';

    errorElement.querySelector(".custom-alert-text").textContent = message;
}

function showClientValidationError(message, errorType) {
    currentClientErrorType = errorType || "required";
    let errorElement = document.getElementById("client-validation-error");

    if (!errorElement) {
        errorElement = document.createElement("div");
        errorElement.id = "client-validation-error";
        errorElement.className = "alert alert-danger d-flex align-items-start";
        errorElement.setAttribute("role", "alert");

        const messageArea = document.getElementById("client-validation-message-area");
        const container = document.querySelector(".container-fluid");

        if (messageArea) {
            messageArea.appendChild(errorElement);
        } else if (container) {
            container.insertBefore(errorElement, container.firstChild);
        } else {
            document.body.insertBefore(errorElement, document.body.firstChild);
        }
    }

    setClientValidationErrorContent(errorElement, message);
    errorElement.style.display = "flex";
    errorElement.scrollIntoView({ behavior: "smooth", block: "start" });
}

// 現在の表示言語に合わせ、必須入力漏れメッセージを返す。
function getClientRequiredMessage() {
    return currentLanguage === "vi" ? REQUIRED_INPUT_MESSAGE_VI : REQUIRED_INPUT_MESSAGE_JA;
}

// 現在の表示言語に合わせ、不良分類コード重複メッセージを返す。
function getDuplicateDefectCodeMessage() {
    return currentLanguage === "vi"
            ? "Có nhiều mã phân loại lỗi giống nhau. Hãy tránh chọn trùng."
            : "同じ不良分類コードが複数選択されています。重複を避けてください。";
}

// 表示中のエラー種別に合わせ、翻訳切替後も同じ意味のエラーメッセージを再表示する。
function getCurrentClientErrorMessage() {
    return currentClientErrorType === "duplicateDefect"
            ? getDuplicateDefectCodeMessage()
            : getClientRequiredMessage();
}

// 登録ボタン押下時、最初に未入力または不正となった入力欄へフォーカスを移すための対象を探す。
function findFirstInvalidControl(form) {
    const controls = form.querySelectorAll("input, select, textarea");

    for (let i = 0; i < controls.length; i++) {
        const control = controls[i];

        if (control.type === "hidden" || control.disabled) {
            continue;
        }

        if (!control.checkValidity()) {
            return control;
        }
    }

    return null;
}


/* ==================================================
   画面状態変更
================================================== */
function changeForm() {
    // 承認印がある場合は承認、なければ未完了として扱う。
    // 一時保存時はServlet側で一時保存へ上書きする。
    const status = document.getElementById("status");
    const approver = document.getElementById("approver");

    if (!status || !approver) {
        return;
    }

    if (approver.value.trim() !== "") {
        status.value = "承認";
    } else if (status.value !== "一時保存") {
        status.value = "未完了";
    }
}


/* ==================================================
   ハンコ表示
================================================== */
// 承認印は縦書き風に見せるため、1文字ごとに改行して表示する。
function formatStampName(value) {
    if (!value) {
        return "";
    }

    return value.split("").join("<br>");
}

// 承認印プルダウンの選択値を表示欄とhidden項目へ反映する。
function changeStampSelect(select) {
    if (!select) {
        return;
    }

    const display = document.getElementById(select.id + "_display");

    if (display) {
        display.innerHTML = formatStampName(select.value);
    }

    if (select.id === "approverstamp") {
        const approver = document.getElementById("approver");

        if (approver) {
            approver.value = select.value;
        }
    }

    changeForm();
}

// 更新画面表示時に、保存済み承認者を承認印表示へ復元する。
function initializeStampDisplay() {
    const stampSelects = document.querySelectorAll(".stamp-select-input");

    stampSelects.forEach(function(select) {
        changeStampSelect(select);
    });
}


/* ==================================================
   品番 → 品名 Ajax
================================================== */
function getPartnumberSearchInput(index) {
    // A～F行ごとに検索欄を持つため、select側と同じindexで検索欄を取得する。
    // nameを付けていない検索欄はPOST配列に含まれないため、保存処理の行対応を崩さない。
    const searchInputs = document.querySelectorAll(".partnumber-search-input");
    return searchInputs && searchInputs.length > index ? searchInputs[index] : null;
}

// ------------------------------------------------------------
// 処理概要：品番selectの既存候補を頭文字で絞り込む
// 目的　　：既存のリスト選択方式を残したまま、候補数が多い場合でも品番を探しやすくする
// 注意点　：検索inputはDB送信対象外。保存値は従来通りname="partnumber"のselectから送信する
// ------------------------------------------------------------
function filterPartnumberOptions(index) {
    // 同じ行の品番selectと検索inputを取得する。
    // partnumberは複数行で同じnameを使うため、配列indexでA～Fの対応を取る。
    const partnumberElements = document.getElementsByName("partnumber");
    const partnumberElement = partnumberElements[index];
    const searchInput = getPartnumberSearchInput(index);

    if (!partnumberElement || !searchInput) {
        return;
    }

    // 入力値は既存の正規化関数を通し、大文字小文字の差で検索漏れが出ないよう大文字に寄せる。
    const keyword = normalizeFormValue(searchInput.value).toUpperCase();

    for (let i = 0; i < partnumberElement.options.length; i++) {
        const option = partnumberElement.options[i];
        const optionValue = normalizeFormValue(option.value).toUpperCase();

        // 空欄の「品番を選択」は常に表示し、検索を空にした時は全候補を元に戻す。
        // option自体は削除せずhiddenで非表示にし、既存のBaseWorkInfo候補リストを保持する。
        option.hidden = keyword !== "" && optionValue !== "" && !optionValue.startsWith(keyword);
    }

    // 現在選択中の品番が検索結果外になった場合は、誤登録を防ぐため未選択へ戻す。
    // ここで品名候補も再読込し、前回品番に紐づく品名が残らないようにする。
    if (partnumberElement.selectedOptions.length > 0 && partnumberElement.selectedOptions[0].hidden) {
        partnumberElement.value = "";
        changePartnumber(index);
        updateConditionalRequired();
    }
}

function syncPartnumberSearchInput(index) {
    // selectで確定した品番を検索欄へ戻し、画面上で「どの品番を選択中か」を確認しやすくする。
    // この処理は表示補助だけで、DB登録値はselectのvalueをそのまま使用する。
    const partnumberElements = document.getElementsByName("partnumber");
    const partnumberElement = partnumberElements[index];
    const searchInput = getPartnumberSearchInput(index);

    if (!partnumberElement || !searchInput) {
        return;
    }

    // selectで選んだ品番を検索欄にも表示し、タブレット操作時の確認漏れを防ぐ。
    searchInput.value = partnumberElement.value;
    // 選択後は該当品番に候補を絞った状態にし、隣接行の候補表示には影響させない。
    filterPartnumberOptions(index);
}

function changePartnumber(index) {
    // 品番を変更した場合は、前回選択していた品名を保持しない。
    // 目的：BaseWorkInfoで紐づいていない品名が残ることを防止する。
    const productnameElements = document.getElementsByName("productname");
    const productnameElement = productnameElements[index];

    if (productnameElement) {
        productnameElement.setAttribute("data-selected", "");
    }

    loadProductName(index);
    changeForm();
}

function loadProductName(index) {
    // ------------------------------------------------------------
    // 処理概要：選択された品番に紐づく品名候補を取得する
    // 目的　　：BaseWorkInfoの登録内容に存在する品名だけを選択可能にする
    // 注意点　：更新画面の初期表示ではdata-selectedの品名を復元する
    // ------------------------------------------------------------
    const partnumberElements = document.getElementsByName("partnumber");
    const productnameElements = document.getElementsByName("productname");

    const partnumberElement = partnumberElements[index];
    const productnameElement = productnameElements[index];

    if (!partnumberElement || !productnameElement) {
        return;
    }

    const partnumber = partnumberElement.value;
    const selectedProductname = productnameElement.getAttribute("data-selected") || "";

    // disabledにするとPOST時にproductname配列から除外され、A～F行の保存位置がずれる。
    // Ajax読込中もselectは有効のままにし、更新画面で保持している品名を送信できる状態にする。
    productnameElement.innerHTML = "<option value=\"\" data-ja=\"品名を選択\" data-vi=\"Chọn tên sản phẩm\">品名を選択</option>";

    if (selectedProductname !== "") {
        const selectedOption = document.createElement("option");
        selectedOption.value = selectedProductname;
        selectedOption.textContent = selectedProductname;
        selectedOption.selected = true;
        productnameElement.appendChild(selectedOption);
    }

    updateOptionLabels(currentLanguage);

    if (!partnumber) {
        return;
    }

    const params = new URLSearchParams();
    params.append("mode", "getProductName");
    params.append("partnumber", partnumber);
    // 別タブのゴム画面と混ざらないよう、この画面の区分を品名取得時にも送信する。
    params.append("workGroup", "<%= isResinGroup ? "resin" : "rubber" %>");

    fetch("<%= request.getContextPath() %>/BaseWorkGForm", {
        method: "POST",
        headers: {
            "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8"
        },
        body: params.toString()
    })
    .then(function(response) {
        return response.json();
    })
    .then(function(list) {
        if (!Array.isArray(list)) {
            return;
        }

        const addedProductnames = new Set();

        productnameElement.innerHTML = "<option value=\"\" data-ja=\"品名を選択\" data-vi=\"Chọn tên sản phẩm\">品名を選択</option>";

        list.forEach(function(item) {
            const productname = (item.productname || item.productName || "").trim();

            if (productname === "" || addedProductnames.has(productname)) {
                return;
            }

            addedProductnames.add(productname);

            const option = document.createElement("option");
            option.value = productname;
            option.textContent = productname;

            if (productname === selectedProductname) {
                option.selected = true;
            }

            productnameElement.appendChild(option);
        });

        if (selectedProductname !== "" && !addedProductnames.has(selectedProductname)) {
            // 新マスタ側に同名候補が返らない場合でも、更新前の品名を空で上書きしない。
            const selectedOption = document.createElement("option");
            selectedOption.value = selectedProductname;
            selectedOption.textContent = selectedProductname;
            selectedOption.selected = true;
            productnameElement.appendChild(selectedOption);
        }

        updateOptionLabels(currentLanguage);
        updateConditionalRequired();
    })
    .catch(function(error) {
        console.error("ERROR : 品名取得失敗", error);
        // Ajax失敗時も更新前の品名を保持し、空欄で上書きされることを防止する。
        updateOptionLabels(currentLanguage);
        updateConditionalRequired();
    });
}


/* ==================================================
   合計不良数 自動計算
================================================== */
// 数量計算用に入力値を整数へ変換する。未入力や不正値は0として扱う。
function toNumber(value) {
    const num = parseInt(value, 10);
    return isNaN(num) ? 0 : num;
}

function calculateTotalDefects() {
    // ------------------------------------------------------------
    // 処理概要：不良数合計と仕上数をA～F行ごとに自動計算する
    // 目的　　：仕上数の手入力ミスを防ぎ、良品数＋不良数合計で登録値を統一する
    // 処理内容：不良数1～6を合計し、不良数合計と仕上数へ反映する
    // ------------------------------------------------------------
    const totalDefectInputs = document.getElementsByName("totalnumberdefects");
    const goodQuantityInputs = document.getElementsByName("goodquantity");
    const finishingTotalInputs = document.getElementsByName("total");

    const defectNames = [
        "numberdefects1",
        "numberdefects2",
        "numberdefects3",
        "numberdefects4",
        "numberdefects5",
        "numberdefects6"
    ];

    for (let i = 0; i < totalDefectInputs.length; i++) {
        let total = 0;
        let hasDefectCount = false;

        defectNames.forEach(function(name) {
            const inputs = document.getElementsByName(name);

            if (inputs[i]) {
                if (normalizeFormValue(inputs[i].value) !== "") {
                    hasDefectCount = true;
                }
                total += toNumber(inputs[i].value);
            }
        });

        totalDefectInputs[i].value = hasDefectCount ? total : "";

        if (finishingTotalInputs[i]) {
            const hasGoodQuantity = goodQuantityInputs[i] && normalizeFormValue(goodQuantityInputs[i].value) !== "";
            const goodQuantity = hasGoodQuantity ? toNumber(goodQuantityInputs[i].value) : 0;
            finishingTotalInputs[i].value = (hasGoodQuantity || hasDefectCount) ? goodQuantity + total : "";
        }
    }

    updateConditionalRequired();
}


/* ==================================================
   初期処理
================================================== */
document.addEventListener("DOMContentLoaded", function() {
    const form = document.getElementById("Form");

    if (!form) {
        return;
    }

    const elements = form.querySelectorAll("input[type='text'], input[type='number'], textarea");

    elements.forEach(function(element) {
        // 入力欄を離れた時点で表記ゆれを画面上でも整える。
        element.addEventListener("blur", function() {
            // 手配番号だけは全角数字を半角化せず除去する専用ルールを優先する。
            if (this.id === "arrangementnumber") {
                normalizeArrangementNumberInput(this);
                return;
            }

            this.value = normalizeFormValue(this.value);
        });
    });

    const arrangementNumber = document.getElementById("arrangementnumber");

    if (arrangementNumber) {
        // IME変換中は値を書き換えず、確定後に全角文字を除去して入力操作を妨げないようにする。
        arrangementNumber.addEventListener("input", function(event) {
            if (event.isComposing) {
                return;
            }

            normalizeArrangementNumberInput(this);
            this.setCustomValidity("");
            this.classList.remove("input-required-error");
        });

        // ブラウザー差異に備え、IME確定イベントでも半角数字6桁以内へ再整形する。
        arrangementNumber.addEventListener("compositionend", function() {
            normalizeArrangementNumberInput(this);
        });

        // maxlengthが貼り付け文字列を先に切り捨てることを避け、無効文字除去後の先頭6桁を残す。
        arrangementNumber.addEventListener("paste", function(event) {
            event.preventDefault();

            const clipboardText = event.clipboardData
                    ? event.clipboardData.getData("text")
                    : "";
            const selectionStart = this.selectionStart == null ? this.value.length : this.selectionStart;
            const selectionEnd = this.selectionEnd == null ? selectionStart : this.selectionEnd;

            this.value = this.value.slice(0, selectionStart)
                    + clipboardText
                    + this.value.slice(selectionEnd);
            normalizeArrangementNumberInput(this);
            this.setCustomValidity("");
            this.classList.remove("input-required-error");
        });
    }

    const partnumberElements = document.getElementsByName("partnumber");

    for (let i = 0; i < partnumberElements.length; i++) {
        loadProductName(i);
    }

    for (let defectIndex = 1; defectIndex <= 6; defectIndex++) {
        const defectCodeElements = document.getElementsByName("defectclassificationcode" + defectIndex);

        for (let i = 0; i < defectCodeElements.length; i++) {
            defectCodeElements[i].addEventListener("change", function() {
                validateDuplicateDefectCodes(true);
            });
        }
    }

    initializeWorkDetailsCodes();
    initializeStampDisplay();
    calculateTotalDefects();
    validateDuplicateDefectCodes(false);
    updateConditionalRequired();
    applyLanguage(currentLanguage);
    updateFontSizeButtonLabel();
});


/* ==================================================
   一時保存ボタン処理
================================================== */
function setSubmitButtonsDisabled(disabled) {
    // タブレット端末ではタップ反応待ち中に連続押下されやすいため、送信中だけ保存ボタンを無効化する。
    document.querySelectorAll(".btn-draft, #registration").forEach(function(button) {
        button.disabled = disabled;
    });
}

// 一時保存は途中入力を許可するため、必須チェックを行わず正規化と自動計算だけ実施して送信する。
function submitDraft(event) {
    event.preventDefault();

    const form = document.getElementById("Form");
    const saveMode = document.getElementById("saveMode");

    if (saveMode) {
        saveMode.value = "draft";
    }

    // 手配番号は共通正規化で全角数字へ変換される前に専用整形し、一時保存では途中入力を許可する。
    normalizeArrangementNumberInput(document.getElementById("arrangementnumber"));
    normalizeFormInputs(form);
    calculateTotalDefects();
    setSubmitButtonsDisabled(true);
    form.submit();
}


/* ==================================================
   登録ボタン処理
   ※ 画面入力は送信前に半角・前後スペース除去へ整える
================================================== */
// 登録/更新は正規化、自動計算、条件付き必須、重複チェックを通してから送信する。
function submitForm(event) {
    event.preventDefault();

    const form = document.getElementById("Form");
    const saveMode = document.getElementById("saveMode");

    if (saveMode) {
        saveMode.value = "";
    }

    // 手配番号の専用チェックを既存必須チェック・ブラウザー標準検証より先に実行する。
    if (!validateArrangementNumber()) {
        setSubmitButtonsDisabled(false);
        return false;
    }

    normalizeFormInputs(form);
    calculateTotalDefects();
    updateConditionalRequired();
    changeForm();

    document.body.classList.add("has-input-error");

    const isConditionalValid = validateConditionalRequired(true);
    const isDuplicateDefectValid = validateDuplicateDefectCodes(true);
    markInvalidRequiredInputs(form);

    if (!isConditionalValid || !isDuplicateDefectValid || !form.checkValidity()) {
        const firstInvalidControl = findFirstInvalidControl(form);

        if (isDuplicateDefectValid) {
            showClientValidationError(getClientRequiredMessage(), "required");
        }

        if (firstInvalidControl) {
            firstInvalidControl.focus();
        }
        setSubmitButtonsDisabled(false);
        return false;
    }

    setSubmitButtonsDisabled(true);
    form.submit();
}
</script>

</body>
</html>
