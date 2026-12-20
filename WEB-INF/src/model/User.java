package model;

import java.io.Serializable;

/**
 * ログインユーザー情報を保持するModel。
 *
 * Login Servletで認証に使用し、認証成功後はsession属性「loginUser」として保持する。
 * 画面側ではauthorityを参照し、管理者だけに許可するボタン・リンクの表示制御を行う。
 */
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;      // ログイン画面のユーザー名入力値
    private String pass;      // ログイン画面のパスワード入力値
    private String authority; // DBカラム：authority。管理者、承認者、作業者などの権限

    public User() {
    }

    public User(String name, String pass) {
        this(name, pass, "");
    }

    public User(String name, String pass, String authority) {
        this.name = name;
        this.pass = pass;
        this.authority = authority;
    }

    public String getName() {
        return name;
    }

    public String getPass() {
        return pass;
    }

    public String getAuthority() {
        return authority;
    }

    public void setAuthority(String authority) {
        this.authority = authority;
    }

    /**
     * ログインユーザーが管理者権限か確認する。
     *
     * @return authorityが「管理者」の場合true
     */
    public boolean isAdmin() {
        return "管理者".equals(authority);
    }

    /** Login Servletの共通ユーザー名と照合し、Analysisのメニュー・直接アクセスで同じ判定を使う。 */
    public boolean isIndividualAccount() {
        // ユーザー名がないセッションを個人アカウントとして扱わない。
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        String normalized = name.trim();
        // 共通アカウント名は全角・半角の既存表記を両方除外する。管理者権限の判定とは別条件。
        return !"共通ユーザー".equals(normalized) && !"共通ﾕｰｻﾞｰ".equals(normalized);
    }
}
