package servlet;

import java.io.IOException;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import dao.BaseWorkDAO;
import model.BaseWorkInfo;
import model.User;
import util.FormValueNormalizer;

/*
 * 製品情報マスタ入力フォーム用Servlet。
 * 品番・品名を登録/更新する。
 */
@WebServlet("/BaseWorkForm")
public class BaseWorkForm extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private BaseWorkDAO productComponentDAO = new BaseWorkDAO();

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

    // hiddenのIDなど数値項目を正規化してintへ変換する。空欄は新規扱いの0へ寄せる。
    private int toInt(String value) {
        value = FormValueNormalizer.normalize(value);
        if (value.equals("")) {
            return 0;
        }
        return Integer.parseInt(value);
    }

    // 品番・品名はDB登録前に共通正規化を通し、全角英数字や前後スペースを吸収する。
    private String toStr(String value) {
        return FormValueNormalizer.normalize(value);
    }

    /*
     * ==================================================
     * 入力チェック
     * ==================================================
     */
    private String validateProductInfo(String partnumber, String productname) {

        if (partnumber.equals("")) {
            return "品番を入力してください。";
        }

        if (productname.equals("")) {
            return "品名を入力してください。";
        }

        return null;
    }

    // 画面ヘッダーのログイン表示用に、sessionのログインユーザーをrequestへ設定する。
    private void setLoginUser(HttpServletRequest request) {
        HttpSession session = request.getSession();
        User loginUser = (User) session.getAttribute("loginUser");
        request.setAttribute("loginUser", loginUser);
    }

    private void forwardForm(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {
        setLoginUser(request);
        RequestDispatcher rd = request.getRequestDispatcher("/WEB-INF/view/baseworkform.jsp");
        rd.forward(request, response);
    }

    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        String action = request.getParameter("action");
        String id = request.getParameter("id");

        System.out.println("DEBUG  : doGetaction = " + action);

        if ("update".equals(action) && id != null && !id.isEmpty()) {
            int productId = parseId(id);
            if (productId <= 0) {
                HttpSession session = request.getSession();
                session.setAttribute("err", "編集対象を確認できませんでした。");
                response.sendRedirect(request.getContextPath() + "/BaseWorkList");
                return;
            }

            BaseWorkInfo productcomponentinfo =
                    productComponentDAO.findOne(productId);

            request.setAttribute("productcomponentinfo", productcomponentinfo);
            request.setAttribute("msg", "項目を編集してください。");
        }

        forwardForm(request, response);
    }

    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        String id = request.getParameter("id");

        System.out.println("DEBUG  : doPostid = " + id);

        String partnumber = toStr(request.getParameter("partnumber"));
        String productname = toStr(request.getParameter("productname"));

        String errorMessage = validateProductInfo(partnumber, productname);

        BaseWorkInfo productcomponentinfo = new BaseWorkInfo(
                partnumber,
                productname
        );

        int productId = parseId(id);

        if (productId > 0) {
            productcomponentinfo.setId(productId);
        }

        if (errorMessage != null) {
            request.setAttribute("productcomponentinfo", productcomponentinfo);
            request.setAttribute("err", errorMessage);
            forwardForm(request, response);
            return;
        }

        if (productId > 0) {
            System.out.println("DEBUG  : update productcomponent id = " + productId);
            productComponentDAO.updateOne(productcomponentinfo);

            HttpSession session = request.getSession();
            session.setAttribute("msg", "1件更新しました。");
        } else {
            System.out.println("DEBUG  : insert productcomponent");
            productComponentDAO.insertOne(productcomponentinfo);

            HttpSession session = request.getSession();
            session.setAttribute("msg", "1件登録しました。");
        }

        response.sendRedirect(request.getContextPath() + "/BaseWorkList");
    }
}
