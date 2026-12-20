package servlet;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import com.google.gson.Gson;

import dao.BaseWorkGDAO;
import dao.FinishingInfoDAO;
import dao.BaseWorkDAO;
import dao.UserDAO;
import model.BaseWorkGInfo;
import model.FinishingInfo;
import model.BaseWorkInfo;
import model.User;
import model.UserInfo;
import util.FormValueNormalizer;

/*
 * 仕上げ日報入力フォーム用Servlet。
 * 新規/更新表示、Ajaxによる品番連動、登録/一時保存時の親子テーブル保存を担当する。
 */
@WebServlet("/BaseWorkGForm")
public class BaseWorkGForm extends HttpServlet {


    private static final long serialVersionUID = 1L;


    // ------------------------------------------------------------
    // 処理概要：URLまたはhidden項目のIDを数値へ変換する
    // 目的　　：URL直接変更や不正POSTでNumberFormatExceptionが発生することを防止する
    // 注意点　：不正値は0として扱い、更新対象なしとして一覧へ戻す
    // ------------------------------------------------------------
    private int parseId(String id) {
        if (id == null || id.trim().equals("")) {
            return 0;
        }

        try {
            return Integer.parseInt(id.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /* ==================================================
       共通変換処理
    ================================================== */

    /*
     * 画面入力の数値項目は、正規化してからDB保存用のintに変換する。
     * 未入力は0にそろえて、明細行の空欄でも保存処理を止めない。
     */
    private int toInt(String value) {
        value = FormValueNormalizer.normalize(value);
        if (value.equals("")) {
            return 0;
        }
        return Integer.parseInt(value);
    }

    /*
     * 作業時間などの小数項目は、未入力を0として扱う。
     * 画面側の自動計算値もここを通して表記ゆれを吸収する。
     */
    private float toFloat(String value) {
        value = FormValueNormalizer.normalize(value);
        if (value.equals("")) {
            return 0.0f;
        }
        return Float.parseFloat(value);
    }

    /* 文字列項目は前後スペース除去、全角英数字の半角化、不正文字除去を通す。 */
    private String toStr(String value) {
        return FormValueNormalizer.normalize(value);
    }

    // ------------------------------------------------------------
    // 処理概要：手配番号の入力形式を共通正規化前のPOST値で確認する
    // 目的　　：JavaScriptを回避した直接POSTでも、全角文字や6桁以外の値をDBへ保存させない
    // 注意点　：樹脂Gは空欄を許可するが、入力時は6桁。一時保存は半角数字1～6桁も許可する
    // ------------------------------------------------------------
    private boolean isValidArrangementNumber(String value, boolean isDraft, boolean isResin) {
        if (value == null || value.equals("")) {
            return isDraft || isResin;
        }

        return isDraft
                ? value.matches("[0-9]{1,6}")
                : value.matches("[0-9]{6}");
    }

    // 新規作成の区分は正規化して許可値だけ受け付ける。区分未指定の既存リンクはゴムGを開く。
    private String requestedWorkGroup(HttpServletRequest request) {
        String group = FormValueNormalizer.normalize(request.getParameter("workGroup"));
        // 区分パラメータを持たない従来の新規作成リンクとの互換性を保つ。
        if (group.isEmpty()) {
            return BaseWorkGInfo.GROUP_RUBBER;
        }
        // 許可外の値はnullで呼出元へ返し、HTTP 400として登録・表示を止める。
        return BaseWorkGInfo.GROUP_RESIN.equals(group) || BaseWorkGInfo.GROUP_RUBBER.equals(group)
                ? group : null;
    }

    // リクエスト単位で保持し、別タブで開いたゴムG／樹脂Gの入力条件が混ざることを防ぐ。
    private boolean isResinGroup(HttpServletRequest request) {
        return BaseWorkGInfo.GROUP_RESIN.equals(request.getAttribute("workGroup"));
    }

    /*
     * 明細行の配列項目は、行数ずれや未入力でも保存処理が止まらないよう安全に読む。
     * 同じindexが画面上の同じ行を表す。
     */
    private String getArrayStr(String[] array, int index) {
        if (array == null || index >= array.length || array[index] == null) {
            return "";
        }
        return FormValueNormalizer.normalize(array[index]);
    }

    /* 明細行の数値配列は、未入力や存在しない行を0として扱う。 */
    private int getArrayInt(String[] array, int index) {
        if (array == null || index >= array.length) {
            return 0;
        }

        String value = FormValueNormalizer.normalize(array[index]);
        if (value.equals("")) {
            return 0;
        }
        return Integer.parseInt(value);
    }

    /* 明細行の小数配列は、未入力や存在しない行を0として扱う。 */
    private float getArrayFloat(String[] array, int index) {
        if (array == null || index >= array.length) {
            return 0.0f;
        }

        String value = FormValueNormalizer.normalize(array[index]);
        if (value.equals("")) {
            return 0.0f;
        }
        return Float.parseFloat(value);
    }

    // ------------------------------------------------------------
    // 処理概要：承認印にログイン者本人以外が指定されていないか確認する
    // 目的　　：画面改ざんや直接POSTによる不正な承認登録を防止する
    // 注意点　：未選択は未承認として許可し、値がある場合のみログイン者名と一致するか判定する
    // ------------------------------------------------------------
    private String validateApproverSelection(String approver, User loginUser) {
        String approverName = FormValueNormalizer.normalize(approver);

        if (approverName.equals("")) {
            return "";
        }

        if (loginUser == null || loginUser.getName() == null) {
            return "承認印はログイン者本人のみ選択できます。";
        }

        String authority = FormValueNormalizer.normalize(loginUser.getAuthority());

        if (!"管理者".equals(authority) && !"承認者".equals(authority)) {
            return "承認印は管理者または承認者のみ選択できます。";
        }

        String loginUserName = FormValueNormalizer.normalize(loginUser.getName());

        if (!approverName.equals(loginUserName)) {
            return "承認印はログイン者本人のみ選択できます。";
        }

        return "";
    }

    // A～F行の文字列配列で、対象行が未入力かどうかを安全に判定する。
    private boolean isBlankArrayValue(String[] array, int index) {
        return getArrayStr(array, index).equals("");
    }

    // 作業時間など、0より大きい値が必要な配列項目を安全に判定する。
    private boolean isPositiveArrayFloat(String[] array, int index) {
        if (array == null || index >= array.length || array[index] == null) {
            return false;
        }

        String value = FormValueNormalizer.normalize(array[index]);
        if (value.equals("")) {
            return false;
        }

        try {
            return Float.parseFloat(value) > 0.0f;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // 不良数量1～6のいずれかに値が入っているか確認する。0は有効な入力値として扱う。
    private boolean hasAnyDefectCountInput(HttpServletRequest request, int rowIndex) {
        for (int defectIndex = 1; defectIndex <= 6; defectIndex++) {
            String[] defectCountArray = request.getParameterValues("numberdefects" + defectIndex);

            if (!isBlankArrayValue(defectCountArray, rowIndex)) {
                return true;
            }
        }

        return false;
    }

    // 不良項目1～6のいずれかにコードが選択されているか確認する。
    private boolean hasAnyDefectCodeInput(HttpServletRequest request, int rowIndex) {
        for (int defectIndex = 1; defectIndex <= 6; defectIndex++) {
            String[] defectCodeArray = request.getParameterValues("defectclassificationcode" + defectIndex);

            if (!isBlankArrayValue(defectCodeArray, rowIndex)) {
                return true;
            }
        }

        return false;
    }

    // ------------------------------------------------------------
    // 処理概要：仕上げ明細のA～F行が入力対象か判定する
    // 目的　　：入力予定のない行を必須チェック・保存対象から外し、行グループ単位で入力制御する
    // 注意点　：不良数量の0は有効な入力値のため、空欄ではない場合は入力済みとして扱う
    // ------------------------------------------------------------
    private boolean hasFinishingRowInput(
            HttpServletRequest request,
            int rowIndex,
            String[] workdetailsArray,
            String[] workerArray,
            String[] partnumberArray,
            String[] productnameArray,
            String[] moldingdateArray,
            String[] goodquantityArray,
            String[] totalArray,
            String[] worktimeArray
    ) {
        return !isBlankArrayValue(workdetailsArray, rowIndex)
                || !isBlankArrayValue(workerArray, rowIndex)
                || !isBlankArrayValue(partnumberArray, rowIndex)
                || !isBlankArrayValue(productnameArray, rowIndex)
                || !isBlankArrayValue(moldingdateArray, rowIndex)
                || !isBlankArrayValue(goodquantityArray, rowIndex)
                || !isBlankArrayValue(totalArray, rowIndex)
                || !isBlankArrayValue(worktimeArray, rowIndex)
                || hasAnyDefectCodeInput(request, rowIndex)
                || hasAnyDefectCountInput(request, rowIndex);
    }

    // ------------------------------------------------------------
    // 処理概要：仕上げ明細の条件付き必須入力を確認する
    // 目的　　：作業内容記号・品番・品名・成形日・良品数・仕上数・作業時間・不良数量の一部だけ入力した状態での登録漏れを防止する
    // 注意点　：一時保存は途中入力を許可するため、通常登録・更新時のみ呼び出す
    // ------------------------------------------------------------
    private String validateFinishingRequiredInputs(HttpServletRequest request) {
        String[] labels = {"A", "B", "C", "D", "E", "F"};

        String[] workdetailsArray = request.getParameterValues("workdetails");
        String[] workerArray = isResinGroup(request) ? null : request.getParameterValues("worker");
        String[] partnumberArray = request.getParameterValues("partnumber");
        String[] productnameArray = request.getParameterValues("productname");
        String[] moldingdateArray = request.getParameterValues("moldingdate");
        String[] goodquantityArray = request.getParameterValues("goodquantity");
        String[] totalArray = request.getParameterValues("total");
        String[] worktimeArray = request.getParameterValues("worktime");

        for (int i = 0; i < labels.length; i++) {
            boolean hasRowInput = hasFinishingRowInput(
                    request,
                    i,
                    workdetailsArray,
                    workerArray,
                    partnumberArray,
                    productnameArray,
                    moldingdateArray,
                    goodquantityArray,
                    totalArray,
                    worktimeArray
            );

            if (hasRowInput) {
                if (isBlankArrayValue(workdetailsArray, i)) {
                    return labels[i] + "行：この行に入力があるため、作業内容記号は必須です。";
                }
                // 成形作業者はゴムGのみ必須。樹脂Gでは画面にも保存項目にも使用しない。
                if (!isResinGroup(request) && isBlankArrayValue(workerArray, i)) {
                    return labels[i] + "行：この行に入力があるため、成形作業者は必須です。";
                }
                if (isBlankArrayValue(partnumberArray, i)) {
                    return labels[i] + "行：この行に入力があるため、品番は必須です。";
                }
                if (isBlankArrayValue(productnameArray, i)) {
                    return labels[i] + "行：この行に入力があるため、品名は必須です。";
                }
                if (isBlankArrayValue(moldingdateArray, i)) {
                    return labels[i] + "行：この行に入力があるため、成形日は必須です。";
                }
                if (isBlankArrayValue(goodquantityArray, i)) {
                    return labels[i] + "行：この行に入力があるため、良品数は必須です。";
                }
                if (isBlankArrayValue(totalArray, i)) {
                    return labels[i] + "行：この行に入力があるため、仕上数は必須です。";
                }
                if (!isPositiveArrayFloat(worktimeArray, i)) {
                    return labels[i] + "行：作業時間は0より大きい値を入力してください。";
                }
            }

            for (int defectIndex = 1; defectIndex <= 6; defectIndex++) {
                String[] defectCodeArray =
                        request.getParameterValues("defectclassificationcode" + defectIndex);
                String[] defectCountArray =
                        request.getParameterValues("numberdefects" + defectIndex);

                if (!isBlankArrayValue(defectCodeArray, i) && isBlankArrayValue(defectCountArray, i)) {
                    return labels[i] + "行：不良項目" + defectIndex + "が選択されているため、数量は必須です。";
                }
            }

            // 同じ作業内容行の不良項目1～6では、同一の不良分類コードを重複登録させない。
            Set<String> defectCodeSet = new HashSet<>();

            for (int defectIndex = 1; defectIndex <= 6; defectIndex++) {
                String[] defectCodeArray =
                        request.getParameterValues("defectclassificationcode" + defectIndex);
                String defectCode = getArrayStr(defectCodeArray, i);

                if (defectCode.equals("")) {
                    continue;
                }

                if (!defectCodeSet.add(defectCode)) {
                    return "同じ不良分類コードが複数選択されています。重複を避けてください。";
                }
            }
        }

        return "";
    }

    // ------------------------------------------------------------
    // 処理概要：フォーム再表示時に必要な共通マスタをrequestへ設定する
    // 目的　　：新規表示、更新表示、エラー再表示で同じプルダウン候補を使い回す
    // 注意点　：品番候補はfactory_part_master.partsの品番・品名マスタから取得する
    // ------------------------------------------------------------
    private void setCommonFormAttributes(HttpServletRequest request) {
        HttpSession session = request.getSession();
        User loginUser = (User) session.getAttribute("loginUser");

        // Servletは複数リクエストで共有されるため、接続を保持するDAOはこの処理専用にする。
        BaseWorkDAO productComponentDAO = new BaseWorkDAO();
        UserDAO userDAO = new UserDAO();
        List<BaseWorkInfo> partnumberList = productComponentDAO.selectPartNumber(isResinGroup(request));
        List<UserInfo> userinfolist = userDAO.findAll();

        request.setAttribute("loginUser", loginUser);
        request.setAttribute("partnumberList", partnumberList);
        request.setAttribute("userinfolist", userinfolist);
    }

    // ------------------------------------------------------------
    // 処理概要：入力フォームへフォワードする共通処理
    // 目的　　：新規表示、更新表示、エラー再表示の遷移先を統一する
    // ------------------------------------------------------------
    private void forwardForm(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        // 保存済みモデルを優先し、エラー再表示・再編集でも元のグループ仕様を維持する。
        BaseWorkGInfo formInfo = (BaseWorkGInfo) request.getAttribute("baseworkinfo");
        String workGroup = formInfo == null ? requestedWorkGroup(request) : formInfo.getWorkGroup();
        if (workGroup == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "グループ区分が不正です。");
            return;
        }
        request.setAttribute("workGroup", workGroup);
        setCommonFormAttributes(request);

        RequestDispatcher rd =
                request.getRequestDispatcher("/WEB-INF/view/baseworkgform.jsp");
        rd.forward(request, response);
    }

    // ------------------------------------------------------------
    // 処理概要：画面のA～F行から仕上げ明細リストを作成する
    // 目的　　：finishinginfoへ保存する子テーブル情報を1か所で組み立てる
    // 注意点　：columnlabelが空の行は保存対象外にする
    // ------------------------------------------------------------
    private List<FinishingInfo> buildFinishingInfoList(
            int baseworkinfoId,
            HttpServletRequest request
    ) {
        List<FinishingInfo> finishingInfoList = new ArrayList<>();

        String[] columnlabelArray = request.getParameterValues("finishingcolumnlabel");
        String[] workdetailsArray = request.getParameterValues("workdetails");
        // 樹脂Gに成形作業者を直接POSTされても、不要な値は保存せず空文字に統一する。
        String[] workerArray = isResinGroup(request) ? null : request.getParameterValues("worker");
        String[] partnumberArray = request.getParameterValues("partnumber");
        String[] productnameArray = request.getParameterValues("productname");
        String[] moldingdateArray = request.getParameterValues("moldingdate");

        String[] goodquantityArray = request.getParameterValues("goodquantity");
        String[] defectclassificationcode1Array = request.getParameterValues("defectclassificationcode1");
        String[] numberdefects1Array = request.getParameterValues("numberdefects1");

        String[] defectclassificationcode2Array = request.getParameterValues("defectclassificationcode2");
        String[] numberdefects2Array = request.getParameterValues("numberdefects2");

        String[] defectclassificationcode3Array = request.getParameterValues("defectclassificationcode3");
        String[] numberdefects3Array = request.getParameterValues("numberdefects3");

        String[] defectclassificationcode4Array = request.getParameterValues("defectclassificationcode4");
        String[] numberdefects4Array = request.getParameterValues("numberdefects4");

        String[] defectclassificationcode5Array = request.getParameterValues("defectclassificationcode5");
        String[] numberdefects5Array = request.getParameterValues("numberdefects5");

        String[] defectclassificationcode6Array = request.getParameterValues("defectclassificationcode6");
        String[] numberdefects6Array = request.getParameterValues("numberdefects6");

        String[] totalArray = request.getParameterValues("total");
        String[] worktimeArray = request.getParameterValues("worktime");

        if (columnlabelArray == null) {
            return finishingInfoList;
        }

        for (int i = 0; i < columnlabelArray.length; i++) {

            String columnlabel = getArrayStr(columnlabelArray, i);

            if (columnlabel.equals("")) {
                continue;
            }

            if (!hasFinishingRowInput(
                    request,
                    i,
                    workdetailsArray,
                    workerArray,
                    partnumberArray,
                    productnameArray,
                    moldingdateArray,
                    goodquantityArray,
                    totalArray,
                    worktimeArray
            )) {
                continue;
            }

            // 不良数合計と仕上数は画面側でも自動計算するが、直接POST対策としてサーバー側でも再計算する。
            int calculatedTotalDefects =
                    getArrayInt(numberdefects1Array, i)
                    + getArrayInt(numberdefects2Array, i)
                    + getArrayInt(numberdefects3Array, i)
                    + getArrayInt(numberdefects4Array, i)
                    + getArrayInt(numberdefects5Array, i)
                    + getArrayInt(numberdefects6Array, i);
            int calculatedFinishingTotal = getArrayInt(goodquantityArray, i) + calculatedTotalDefects;

            FinishingInfo finishingInfo = new FinishingInfo(
                    baseworkinfoId,
                    columnlabel,
                    getArrayStr(workdetailsArray, i),
                    getArrayStr(workerArray, i),
                    getArrayStr(partnumberArray, i),
                    getArrayStr(productnameArray, i),
                    getArrayStr(moldingdateArray, i),

                    getArrayInt(goodquantityArray, i),
                    calculatedTotalDefects,

                    getArrayStr(defectclassificationcode1Array, i),
                    getArrayInt(numberdefects1Array, i),

                    getArrayStr(defectclassificationcode2Array, i),
                    getArrayInt(numberdefects2Array, i),

                    getArrayStr(defectclassificationcode3Array, i),
                    getArrayInt(numberdefects3Array, i),

                    getArrayStr(defectclassificationcode4Array, i),
                    getArrayInt(numberdefects4Array, i),

                    getArrayStr(defectclassificationcode5Array, i),
                    getArrayInt(numberdefects5Array, i),

                    getArrayStr(defectclassificationcode6Array, i),
                    getArrayInt(numberdefects6Array, i),

                    calculatedFinishingTotal,
                    getArrayFloat(worktimeArray, i)
            );

            finishingInfoList.add(finishingInfo);
        }

        return finishingInfoList;
    }


    /* ==================================================
       GET処理
       ・新規画面表示
       ・更新画面表示
    ================================================== */

    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        /* action/idで新規表示か更新表示かを切り分ける。 */
        String action = request.getParameter("action");
        String idParam = request.getParameter("id");

        System.out.println("DEBUG  : doGetaction = " + action);

        /* ==================================================
           idなし：新規作成画面表示
        ================================================== */
        if (idParam == null || idParam.trim().equals("")) {

            request.setAttribute("baseworkinfo", null);
            request.setAttribute("finishinginfolist", new ArrayList<FinishingInfo>());

            forwardForm(request, response);
            return;
        }

        int id = parseId(idParam);

        if (id <= 0) {
            HttpSession session = request.getSession();
            session.setAttribute("err", "編集対象を確認できませんでした。");
            response.sendRedirect(request.getContextPath() + "/BaseWorkGList");
            return;
        }

        /* ==================================================
           更新画面表示
        ================================================== */
        if ("update".equals(action)) {

            /* 更新画面では親情報と仕上げ明細情報を同じbasework IDでまとめて読み込む。 */
            // 同時に開かれた別フォームのDB接続を上書きしないよう、リクエスト内で生成する。
            BaseWorkGDAO baseWorkDao = new BaseWorkGDAO();
            FinishingInfoDAO finishingInfoDao = new FinishingInfoDAO();
            BaseWorkGInfo baseworkinfo = baseWorkDao.findOne(id);
            List<FinishingInfo> finishinginfolist = finishingInfoDao.findAll(id);

            request.setAttribute("baseworkinfo", baseworkinfo);
            request.setAttribute("finishinginfolist", finishinginfolist);

            request.setAttribute("msg", "項目を編集してください。");

            forwardForm(request, response);
            return;
        }
    }


    /* ==================================================
       POST処理
       ・新規画面表示
       ・Ajax処理
       ・登録更新処理
    ================================================== */

    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        /* POSTはフォーム遷移、Ajax、登録/更新が同じURLへ来るためaction/modeで分岐する。 */
        String action = request.getParameter("action");

        System.out.println("DEBUG  : doPostaction = " + action);

        // ------------------------------------------------------------
        // 処理概要：POST処理でもログインユーザー情報を取得する
        // 目的　　：承認印の本人チェックと、エラー時のフォーム再表示にログイン者情報を使用する
        // 注意点　：Tomcat9環境のため既存どおり javax.servlet の HttpSession を使用する
        // ------------------------------------------------------------
        HttpSession session = request.getSession();
        User loginUser = (User) session.getAttribute("loginUser");
        request.setAttribute("loginUser", loginUser);

        /* ==================================================
           新規作成フォーム表示
           ※ BaseWorkGListの新規作成ボタンからPOSTされた場合
           ※ ここで必ず return して登録処理へ進ませない
        ================================================== */
        if ("baseworkgform".equals(action)) {

            request.setAttribute("baseworkinfo", null);
            request.setAttribute("finishinginfolist", new ArrayList<FinishingInfo>());

            forwardForm(request, response);
            return;
        }


        /* ==================================================
           Ajax用パラメータ取得
        ================================================== */

        /* modeが指定されている場合は、品番・品名の連動Ajaxとして処理する。 */
        String mode = request.getParameter("mode");
        String partnumber = request.getParameter("partnumber");


        /* ==================================================
           Ajax：品番から品名を取得
        ================================================== */

        if ("getProductName".equals(mode)) {
            // Ajaxでも画面の区分を検証し、樹脂画面へゴムの品名が混ざることを防ぐ。
            String workGroup = requestedWorkGroup(request);
            if (workGroup == null) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "グループ区分が不正です。");
                return;
            }


            /* 品番選択後、該当する品名候補だけをJSONで返す。 */
            System.out.println("DEBUG  : getProductName partnumber = " + partnumber);

            // A～F行の品名取得Ajaxは並行実行されるため、DAOと接続を共有しない。
            BaseWorkDAO productComponentDAO = new BaseWorkDAO();
            List<BaseWorkInfo> productnameList =
                    productComponentDAO.selectPartName(partnumber, BaseWorkGInfo.GROUP_RESIN.equals(workGroup));

            response.setContentType("application/json;charset=UTF-8");

            try (PrintWriter out = response.getWriter()) {
                new Gson().toJson(productnameList, out);
            }

            return;
        }


        /* ==================================================
           通常登録・更新処理
        ================================================== */

        // 登録・更新専用のDAO。別のリクエストや品名取得Ajaxと接続を共有しない。
        BaseWorkGDAO baseWorkDao = new BaseWorkGDAO();
        FinishingInfoDAO finishingInfoDao = new FinishingInfoDAO();

        /* 通常保存後の再表示に必要なプルダウン候補は、forwardFormで取得する。 */
        // 正常更新時の不要なマスタ取得と、入力エラー時の二重取得による接続待ちを減らす。


        /* ==================================================
           親テーブル baseworkinfo パラメータ取得
        ================================================== */

        /* 親テーブル(baseworkinfo)の入力値を取得する。 */
        String flag = request.getParameter("flag");
        String arrangementnumber = request.getParameter("arrangementnumber");
        String workinghours = request.getParameter("workinghours");
        String status = request.getParameter("status");
        String saveMode = request.getParameter("saveMode");
        boolean isDraft = "draft".equals(saveMode);

        String workperformancedate = request.getParameter("workperformancedate");
        String workmannumber = request.getParameter("workmannumber");
        String approver = request.getParameter("approver");
        String wastesorting = request.getParameter("wastesorting");

        String id = request.getParameter("id");

        // 更新時はDB区分を正とし、hidden改ざんによる必須チェックの回避を防ぐ。
        int baseworkId = parseId(id);
        BaseWorkGInfo beforeUpdateInfo = baseworkId > 0 ? baseWorkDao.findOne(baseworkId) : null;
        if (baseworkId > 0 && beforeUpdateInfo == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "更新対象の日報が見つかりません。");
            return;
        }
        String workGroup = beforeUpdateInfo == null ? requestedWorkGroup(request) : beforeUpdateInfo.getWorkGroup();
        if (workGroup == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "グループ区分が不正です。");
            return;
        }
        request.setAttribute("workGroup", workGroup);

        /* 一時保存ボタンの場合は、画面の状態に関係なくstatusを一時保存へ固定する。 */
        if (isDraft) {
            status = "一時保存";
        }

        // 手配番号は全角文字を半角へ変換する共通正規化より先に、受信したPOST値をそのまま検証する。
        // これにより、直接POSTされた全角数字や空白付き文字列が正規化後に通過することを防止する。
        boolean isArrangementNumberValid = isValidArrangementNumber(arrangementnumber, isDraft, isResinGroup(request));

        // エラー差し戻し時も入力内容を確認できるようnullだけ空文字へ置き換える。正常値は数字文字列のまま保存する。
        arrangementnumber = arrangementnumber == null ? "" : arrangementnumber;


        /* ==================================================
           ① 親テーブル baseworkinfo 作成
        ================================================== */

        /* 親テーブル保存用モデルを作成する。ここで全項目を正規化・型変換する。 */
        BaseWorkGInfo baseworkinfo = new BaseWorkGInfo(
                toInt(flag),
                arrangementnumber,
                toStr(workinghours),
                toStr(status),
                toStr(workperformancedate),
                toStr(workmannumber),
                toStr(approver),
                toStr(wastesorting)
        );

        // 更新画面へエラーで戻る場合も同じ日報IDを保持する。
        baseworkinfo.setWorkGroup(workGroup);

        if (baseworkId > 0) {
            baseworkinfo.setId(baseworkId);
        }

        if (!isArrangementNumberValid) {
            request.setAttribute("err", isDraft
                    ? "一時保存の手配番号は半角数字6桁以内で入力してください。"
                    : "手配番号は6桁の数字で入力してください。");
            request.setAttribute("baseworkinfo", baseworkinfo);
            request.setAttribute("finishinginfolist", buildFinishingInfoList(baseworkinfo.getId(), request));

            forwardForm(request, response);
            return;
        }

        // ------------------------------------------------------------
        // 処理概要：仕上げ明細の条件付き必須チェックをサーバー側でも実行する
        // 目的　　：JavaScript無効・画面改ざん・直接POSTでも、登録漏れのある日報保存を防止する
        // 注意点　：一時保存は途中入力を許可するため、通常登録・更新時だけチェックする
        // ------------------------------------------------------------
        if (!isDraft) {
            if (toStr(workinghours).equals("")) {
                request.setAttribute("err", "日勤夜勤区分を選択してください。");
                request.setAttribute("baseworkinfo", baseworkinfo);
                request.setAttribute("finishinginfolist", buildFinishingInfoList(baseworkinfo.getId(), request));

                forwardForm(request, response);
                return;
            }

            String finishingRequiredError = validateFinishingRequiredInputs(request);

            if (!finishingRequiredError.equals("")) {
                request.setAttribute("err", finishingRequiredError);
                request.setAttribute("baseworkinfo", baseworkinfo);
                request.setAttribute("finishinginfolist", buildFinishingInfoList(baseworkinfo.getId(), request));

                forwardForm(request, response);
                return;
            }
        }

        // ------------------------------------------------------------
        // 処理概要：承認印がログイン者本人かどうかを登録前に確認する
        // 目的　　：select要素を改ざんしてログイン者以外を承認者として保存する操作を防止する
        // 注意点　：未選択は未承認として扱い、エラー時は入力値を保持してフォームへ戻す
        // ------------------------------------------------------------
        String approverError = "";

        if (baseworkId > 0) {
            String beforeApprover = beforeUpdateInfo == null ? "" : FormValueNormalizer.normalize(beforeUpdateInfo.getApprover());
            String currentApprover = FormValueNormalizer.normalize(approver);

            if (!beforeApprover.equals(currentApprover)) {
                approverError = validateApproverSelection(approver, loginUser);
            }
        } else {
            approverError = validateApproverSelection(approver, loginUser);
        }

        if (!approverError.equals("")) {

            // 不正な承認者名は画面へ戻さず、承認印を未選択状態に戻す
            baseworkinfo.setApprover("");

            request.setAttribute("err", approverError);
            request.setAttribute("baseworkinfo", baseworkinfo);
            request.setAttribute("finishinginfolist", buildFinishingInfoList(baseworkinfo.getId(), request));

            forwardForm(request, response);
            return;
        }


        int baseworkinfoId = 0;


        /* ==================================================
           ② 親テーブル 登録・更新
        ================================================== */

        if (baseworkId > 0) {

            /* 更新時は親を更新し、子テーブルは同じbasework IDの明細を作り直す。 */
            baseworkinfo.setId(baseworkId);

            if (!baseWorkDao.updateOne(baseworkinfo)) {
                session.setAttribute("err", "仕上げ日報の更新中にエラーが発生しました。時間をおいて再度実行してください。");
                response.sendRedirect(request.getContextPath() + "/BaseWorkGList");
                return;
            }

            baseworkinfoId = baseworkId;

            if (!finishingInfoDao.deleteAll(baseworkinfoId)) {
                session.setAttribute("err", "仕上げ明細の更新準備中にエラーが発生しました。時間をおいて再度実行してください。");
                response.sendRedirect(request.getContextPath() + "/BaseWorkGList");
                return;
            }

        } else {

            /* 新規登録時はinsert後に採番されたIDを子テーブル保存で使用する。 */
            if (!baseWorkDao.insertOne(baseworkinfo) || baseworkinfo.getId() <= 0) {
                session.setAttribute("err", "仕上げ日報の登録中にエラーが発生しました。時間をおいて再度実行してください。");
                response.sendRedirect(request.getContextPath() + "/BaseWorkGList");
                return;
            }

            baseworkinfoId = baseworkinfo.getId();

            System.out.println("DEBUG  : baseworkinfo generatedId = " + baseworkinfoId);
        }


        /* ==================================================
           ③ 子テーブル finishinginfo 登録
        ================================================== */

        /* A～Fの仕上げ明細行。各配列の同じindexが画面上の同じ行に対応する。 */
        List<FinishingInfo> finishingInfoList = buildFinishingInfoList(baseworkinfoId, request);

        if (!finishingInfoDao.insertAll(finishingInfoList)) {
            session.setAttribute("err", "仕上げ明細の保存中にエラーが発生しました。時間をおいて再度実行してください。");
            response.sendRedirect(request.getContextPath() + "/BaseWorkGList");
            return;
        }

        session.setAttribute("msg", isDraft
                ? "1件一時保存しました。"
                : (baseworkId > 0 ? "1件更新しました。" : "1件登録しました。"));


        /* ==================================================
           登録・更新後：一覧画面へ
        ================================================== */

        // POST後はBaseWorkGListへリダイレクトし、一覧取得と画面表示をBaseWorkGList Servletへ任せる。
        // タブレット端末の連続操作などで既にレスポンスが確定している場合は、二重リダイレクトによる500エラーを避ける。
        if (response.isCommitted()) {
            System.out.println("DEBUG  : BaseWorkGForm redirect skipped because response is already committed.");
            return;
        }

        response.sendRedirect(request.getContextPath() + "/BaseWorkGList");
        return;
    }
}
