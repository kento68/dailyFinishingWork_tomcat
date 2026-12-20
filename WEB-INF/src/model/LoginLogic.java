package model;

import dao.UserDAO;

/*
 * ログイン判定ロジック。
 * ログイン画面で選択されたユーザーIDとPINを、名前マスタ(user_master.users)で認証する。
 */
public class LoginLogic {
    // ------------------------------------------------------------
    // 処理概要：ログイン画面の入力値をDBの有効ユーザーと照合する
    // 目的　　：固定PINではなく、名前マスタに登録されたuserid/PIN/権限でログイン管理する
    // 注意点　：PINをログへ出力せず、認証成功時だけsession保存用Userへ変換する
    // ------------------------------------------------------------
    public User authenticate(User user) {
        if (user == null || user.getName() == null || user.getPass() == null) {
            return null;
        }

        String userid = user.getName().trim();
        String pin = user.getPass().trim();

        if (userid.equals("") || pin.equals("")) {
            return null;
        }

        UserInfo userinfo = new UserDAO().findByUseridAndPin(userid, pin);

        if (userinfo == null) {
            return null;
        }

        // 画面表示名は作業者名、権限制御はDBのauthorityを使用する。
        return new User(userinfo.getName(), "", userinfo.getAuthority());
    }

    /*
     * 旧処理との互換用。
     * Login Servletではauthenticateを使用するが、既存呼び出しが残っていてもDB認証結果で判定する。
     */
    public boolean execute(User user) {
        return authenticate(user) != null;
    }
}
