package servlet;

import java.io.IOException;
import java.util.regex.Pattern;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import dao.UserDAO;
import model.LoginLogic;
import model.User;

/**
 * ログイン処理用Servlet。
 *
 * ログイン画面から送信されたユーザーIDとPINを確認し、
 * 認証成功時のみ権限情報を含むログインユーザー情報をsessionへ保存する。
 * Tomcat9環境のため、Servlet APIはjavax.servlet系を使用する。
 */
@WebServlet("/Login")
public class Login extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private static final String COMMON_USER_NAME = "共通ユーザー";
    private static final String COMMON_USER_NAME_HALF = "共通ﾕｰｻﾞｰ";
    private static final String WORKER_AUTHORITY = "作業者";

    // 画面表示、SQL、CSV出力で問題になりやすい文字はログイン入力として受け付けない。
    private static final Pattern INVALID_INPUT_PATTERN = Pattern.compile("[<>\"'`\\\\;&|\\p{Cntrl}]");

    /**
     * ログイン画面を表示する。
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        System.out.println("DEBUG : Login doGet");

        setLoginCandidates(request);

        RequestDispatcher dispatcher = request.getRequestDispatcher("/index.jsp");
        dispatcher.forward(request, response);
    }

    /**
     * ログイン認証を行う。
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        System.out.println("DEBUG : Login doPost");

        // ------------------------------------------------------------
        // 処理概要：form入力値をログイン判定前に正規化する
        // 目的　　：表記ゆれ、認証エラー、画面表示不具合を防止する
        // 処理内容：前後スペース除去、半角変換、不正文字チェックを行う
        // ------------------------------------------------------------
        String name = normalizeLoginValue(request.getParameter("name"));
        String pass = normalizeLoginValue(request.getParameter("pass"));

        // ユーザー選択は必須。共通ユーザーだけは現場入力用としてPINなしログインを許可する。
        if (name.isEmpty()) {
            System.out.println("DEBUG : Login validation = user blank");
            forwardLoginError(request, response, "ユーザーを選択してください。", name);
            return;
        }

        // 画面表示やSQLで問題になりやすい文字をログイン入力値から除外する。
        if (containsInvalidInput(name) || containsInvalidInput(pass)) {
            System.out.println("DEBUG : Login validation = invalid character");
            forwardLoginError(request, response, "使用できない文字が含まれています。", name);
            return;
        }

        if (isCommonUser(name)) {
            System.out.println("DEBUG : Login mode = common user");
            loginAsCommonUser(request, response);
            return;
        }

        // 通常ユーザーはPINを必須とし、ユーザーマスタのPINと完全一致で認証する。
        if (pass.isEmpty()) {
            System.out.println("DEBUG : Login validation = pin blank");
            forwardLoginError(request, response, "PINを入力してください。", name);
            return;
        }

        User inputUser = new User(name, pass);
        LoginLogic loginLogic = new LoginLogic();
        User loginUser = loginLogic.authenticate(inputUser);

        // 認証失敗時はログイン画面へ戻す。
        if (loginUser == null) {
            System.out.println("DEBUG : Login result = failed");
            forwardLoginError(request, response, "ログイン情報を確認してください。", name);
            return;
        }

        // 認証成功時のみ、権限情報を含むログインユーザー情報をsessionに保存する。
        HttpSession session = request.getSession();
        session.setAttribute("loginUser", loginUser);
        System.out.println("DEBUG : Login result = success");

        response.sendRedirect(request.getContextPath() + "/BaseWorkGList");
    }

    /**
     * ログイン入力値を正規化する。
     *
     * @param value JSPのformから送信された入力値
     * @return nullを空文字に変換し、前後スペース除去、全角英数字・全角記号・全角スペースを半角化した値
     */
    private String normalizeLoginValue(String value) {
        if (value == null) {
            return "";
        }

        StringBuilder converted = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);

            // 全角スペースは半角スペースへ変換し、空白だけの入力を後続のtrimで未入力扱いにする。
            if (ch == '\u3000') {
                converted.append(' ');
                continue;
            }

            // 全角英数字・全角記号を半角へ変換し、ログイン入力の表記ゆれを防止する。
            if (ch >= '\uFF01' && ch <= '\uFF5E') {
                converted.append((char) (ch - 0xFEE0));
                continue;
            }

            converted.append(ch);
        }

        return converted.toString().trim().replaceAll("[ \\t\\r\\n]+", " ");
    }

    /**
     * ログイン入力値に不正文字が含まれているか確認する。
     *
     * @param value 正規化済みのログイン入力値
     * @return 使用不可文字を含む場合true
     */
    private boolean containsInvalidInput(String value) {
        return INVALID_INPUT_PATTERN.matcher(value).find();
    }

    /**
     * ログインエラー時に入力済みユーザー名とエラーメッセージをindex.jspへ戻す。
     */
    private void forwardLoginError(HttpServletRequest request, HttpServletResponse response, String message, String name)
            throws ServletException, IOException {
        request.setAttribute("err", message);
        request.setAttribute("name", name);
        setLoginCandidates(request);

        RequestDispatcher dispatcher = request.getRequestDispatcher("/index.jsp");
        dispatcher.forward(request, response);
    }

    /**
     * ログイン画面のプルダウン候補をrequestへ設定する。
     */
    private void setLoginCandidates(HttpServletRequest request) {
        request.setAttribute("loginUserList", new UserDAO().findLoginCandidates());
    }

    /**
     * 共通ユーザー選択か判定する。
     */
    private boolean isCommonUser(String name) {
        return COMMON_USER_NAME.equals(name) || COMMON_USER_NAME_HALF.equals(name);
    }

    /**
     * 共通ユーザーとして作業者権限でログインする。
     *
     * 共通アカウントは現場作業用のため、管理者メニューは表示させない。
     */
    private void loginAsCommonUser(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        session.setAttribute("loginUser", new User(COMMON_USER_NAME, "", WORKER_AUTHORITY));
        response.sendRedirect(request.getContextPath() + "/BaseWorkGList");
    }
}
