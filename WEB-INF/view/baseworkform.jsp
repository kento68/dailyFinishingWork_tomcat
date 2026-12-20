<%@ page language="java" contentType="text/html; charset=UTF-8"
    pageEncoding="UTF-8" import="model.*,java.util.*"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<%-- 
    製品情報マスタ入力画面。
    品番・品名を登録/更新する。
--%>
<%
    // ==================================================
    // 編集対象取得
    // ==================================================
    BaseWorkInfo productcomponentinfo =
            (BaseWorkInfo) request.getAttribute("productcomponentinfo");

    String id = "";

    if (productcomponentinfo != null && productcomponentinfo.getId() > 0) {
        id = String.valueOf(productcomponentinfo.getId());
    }

    String partnumber =
            productcomponentinfo == null ? "" : productcomponentinfo.getPartnumber();

    String productname =
            productcomponentinfo == null ? "" : productcomponentinfo.getProductname();

    // ==================================================
    // メッセージ取得
    // ==================================================
    String err = (String) request.getAttribute("err");

    if (err == null) {
        err = (String) session.getAttribute("err");
    }

    boolean hasError = err != null && !err.equals("");

    String msg = (String) request.getAttribute("msg");

    if (msg == null) {
        msg = (String) session.getAttribute("msg");
    }

    session.removeAttribute("err");
    session.removeAttribute("msg");

    // ==================================================
    // ログインユーザー取得
    // ==================================================
    User loginUser = (User) session.getAttribute("loginUser");
%>

<!DOCTYPE html>
<html lang="ja">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no">

<link href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css" rel="stylesheet">
<link rel="stylesheet" href="https://maxcdn.bootstrapcdn.com/bootstrap/4.0.0-beta/css/bootstrap.min.css"
      integrity="sha384-/Y6pD6FV/Vv2HJnA6t+vslU6fwYXjCFtcEpHbNJ0lyAFsXTsjBbfaDjzALeQsN6M"
      crossorigin="anonymous">
<link rel="stylesheet" type="text/css" href="${pageContext.request.contextPath}/css/app-common.css?v=20260630_common">

<title>DailyFinishingWork</title>
</head>

<body>

<div class="container-fluid list-page-container">

<% if (err != null) { %>
<div class="alert alert-danger d-flex align-items-start" role="alert">
  <i class="bi bi-info-circle-fill custom-alert-icon"></i>　　
  <div class="custom-alert-text">
    <%= err %>
  </div>
</div>
<% } %>

<%-- 登録/更新ボタン押下時の画面側必須チェックメッセージ。初期表示では非表示にする。 --%>
<div class="alert alert-danger align-items-start" role="alert" id="client-validation-error" style="display:none;">
  <i class="bi bi-info-circle-fill custom-alert-icon"></i>　　
  <div class="custom-alert-text">
    入力漏れがあります。赤枠の項目を確認してください。
  </div>
</div>

<% if (msg != null) { %>
<div class="alert alert-success d-flex align-items-start" role="alert">
  <i class="bi bi-info-circle-fill custom-alert-icon"></i>　　
  <div class="custom-alert-text">
    <%= msg %>
  </div>
</div>
<% } %>

<form id="Form" action="<%= request.getContextPath() %>/BaseWorkForm" method="post">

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
         画面タイトル
    ================================================== -->
    <h4 class="list-page-title">
        製品情報ﾏｽﾀ 新規入力ﾌｫｰﾑ
    </h4>

<!-- ==================================================
     ① 基本情報
================================================== -->
<fieldset class="form-frame">
  <legend>① 基本情報</legend>

  <div class="frame-note">
    品番・品名の基本情報を入力します。
  </div>

  <div class="form-row">
    <div class="form-group col-sm-6">
      <label for="partnumber" class="required-label" id="partnumber_label"><b>品番:</b></label>
      <input type="text"
             class="form-control"
             id="partnumber"
             name="partnumber"
             value="<%= partnumber %>"
             placeholder="品番を入力してください"
             data-required-message="品番を入力してください。">
    </div>
    
    <div class="form-group col-sm-6">
      <label for="productname" class="required-label" id="productname_label"><b>品名:</b></label>
      <input type="text"
             class="form-control"
             id="productname"
             name="productname"
             value="<%= productname %>"
             placeholder="品名を入力してください"
             data-required-message="品名を入力してください。">
    </div>
  </div>
</fieldset>

<!-- ==================================================
     ボタン
================================================== -->
<div class="button-area">

  <button type="submit" class="btn btn-primary custom-btn" id="registration" onclick="submitForm(event)">
    <%= id == null || id.equals("") ? "登録" : "更新" %>
  </button>

</div>

<% if (id != null && !id.equals("")) { %>
  <input type="hidden" name="id" value="<%= id %>">
<% } %>

<footer class="mt-5">
    <ul class="d-flex justify-content-between align-items-center">
        <li>
            <a href="<%= request.getContextPath() %>/BaseWorkList">
                戻る
            </a>
        </li>
    </ul>
</footer>

</form>
</div>

<script>
const forms = document.getElementsByClassName("form-control");
const alerts = document.getElementsByClassName("alert");
const hasServerError = <%= hasError ? "true" : "false" %>;

for (let i = 0; i < forms.length; i++) {
    forms[i].addEventListener("focus", () => {
        for (let j = 0; j < alerts.length; j++) {
            alerts[j].style.display = "none";
        }
    });
}


/* ==================================================
   入力ルール：全角英数字・全角スペースを半角へ変換
================================================== */

/**
 * 全角英数字・一部記号・全角スペースを半角へ変換
 */
function toFullWidth(value) {
    return normalizeFormValue(value);
}

function normalizeFormValue(value) {
    // 入力値共通：全角英数字・全角スペース・危険文字を登録前に整える。
    // 製品情報マスタでは品番・品名の表記ゆれ防止に使う。
    if (!value) {
        return "";
    }

    return value
            // 全角英数字・全角記号は半角へ寄せる。
            .replace(/[！-～]/g, function(s) {
                return String.fromCharCode(s.charCodeAt(0) - 0xFEE0);
            })
            // 品名などの途中空白は半角スペースだけを残す。
            .replace(/　/g, " ")
            .replace(/[<>]/g, "")
            .trim();
}


/**
 * 旧チェック互換用
 */
function hasHalfWidthAlphaNumber(value) {
    return false;
}


/* ==================================================
   対象項目へ入力ルール適用
================================================== */
function applyFullWidthRule() {
    // 入力中に正規化を行い、画面上でも登録値に近い表記へ揃える。

    const textTargetNames = [
        "partnumber",
        "productname"
    ];

    textTargetNames.forEach(function(name) {
        const elements = document.getElementsByName(name);

        for (let i = 0; i < elements.length; i++) {
            elements[i].addEventListener("input", function() {
                this.value = toFullWidth(this.value);
            });
        }
    });
}


function validateFullWidthInput() {
    return true;
}

function normalizeFormInputs(form) {
    // 登録直前にフォーム全体を正規化し、サーバーへ送る値を最終整形する。
    const elements = form.querySelectorAll("input[type='text'], input[type='number'], textarea");

    elements.forEach(function(element) {
        element.value = normalizeFormValue(element.value);
    });
}

function getRequiredControls(form) {
    // 製品情報マスタの登録に必須となる項目をまとめて取得する。
    // 初期表示で赤枠にしないため、HTML required属性ではなく登録ボタン押下時に判定する。
    return [
        form.querySelector("[name='partnumber']"),
        form.querySelector("[name='productname']")
    ].filter(function(control) {
        return control != null;
    });
}

function clearRequiredErrors(form) {
    // 入力済み項目や再確認前の項目から赤字・赤枠を外す。
    getRequiredControls(form).forEach(function(control) {
        control.classList.remove("input-required-error");
        control.setCustomValidity("");
    });
}

function showClientValidationError() {
    // dailyMoldingWorkと同じように、画面上部へ入力漏れメッセージを表示する。
    const clientError = document.getElementById("client-validation-error");

    if (clientError) {
        clientError.style.display = "flex";
    }
}

function validateRequiredInputs(form, showError) {
    // ------------------------------------------------------------
    // 処理概要：製品情報マスタの必須入力を確認する
    // 目的　　：登録ボタン押下後だけ赤字・赤枠を表示し、初期表示でエラー扱いにしない
    // 処理内容：品番・品名の未入力を確認し、未入力欄へinput-required-errorを付与する
    // ------------------------------------------------------------
    let isValid = true;

    getRequiredControls(form).forEach(function(control) {
        const value = normalizeFormValue(control.value);

        if (value === "") {
            isValid = false;
            control.setCustomValidity(control.dataset.requiredMessage || "入力してください。");

            if (showError) {
                control.classList.add("input-required-error");
            }
            return;
        }

        control.classList.remove("input-required-error");
        control.setCustomValidity("");
    });

    return isValid;
}

document.addEventListener("DOMContentLoaded", function() {
    const form = document.getElementById("Form");

    if (!form) {
        return;
    }

    const elements = form.querySelectorAll("input[type='text'], input[type='number'], textarea");

    elements.forEach(function(element) {
        // 入力欄を離れた時点で表記ゆれを画面上でも整える。
        element.addEventListener("blur", function() {
            this.value = normalizeFormValue(this.value);
        });

        // 登録ボタン押下後に赤枠になった項目は、入力された時点で表示を更新する。
        element.addEventListener("input", function() {
            this.value = normalizeFormValue(this.value);
            validateRequiredInputs(form, document.body.classList.contains("has-input-error"));
        });
    });

    /* ==================================================
       入力ルール適用
    ================================================== */
    applyFullWidthRule();

    if (hasServerError) {
        // サーバー側チェックで戻った場合のみ、未入力欄を赤字・赤枠で再表示する。
        document.body.classList.add("has-input-error");
        validateRequiredInputs(form, true);
    }
});


/* ==================================================
   登録ボタン処理
   ※ 画面入力は送信前に半角・前後スペース除去へ整える
================================================== */
function submitForm(event) {
    // 登録・更新ボタン処理。
    // フォーム正規化を行ってから送信する。

    event.preventDefault();

    if (!validateFullWidthInput()) {
        return false;
    }

    const form = document.getElementById("Form");

    // 登録直前にフォーム全体を正規化し、DBへ入る値を揃える。
    normalizeFormInputs(form);
    clearRequiredErrors(form);
    document.body.classList.add("has-input-error");

    if (!validateRequiredInputs(form, true)) {
        const firstInvalidControl = form.querySelector(".input-required-error");

        if (firstInvalidControl) {
            // focus時に既存メッセージを非表示にする処理があるため、先にfocusしてからエラーを表示する。
            firstInvalidControl.focus();
        }

        showClientValidationError();
        return false;
    }

    form.submit();
}
</script>

</body>
</html>
