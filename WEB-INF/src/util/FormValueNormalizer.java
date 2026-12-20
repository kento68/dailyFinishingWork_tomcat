package util;

/*
 * フォーム入力値の共通正規化クラス。
 * 全角英数字の半角化、前後スペース除去、画面表示に影響する文字の除去をまとめる。
 */
public class FormValueNormalizer {

    /* インスタンス化せず、各Servletから共通関数として呼び出す。 */
    private FormValueNormalizer() {
    }

    /*
     * 登録前にフォーム値を共通ルールで整える。
     * JavaScriptを通らない送信でも、サーバー側で同じ保存ルールを適用する。
     */
    public static String normalize(String value) {
        if (value == null) {
            return "";
        }

        String normalized = toHalfWidth(value)
                .replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "")
                .replace("<", "")
                .replace(">", "")
                .trim();

        return normalized;
    }

    /* 全角英数字と全角スペースを半角へ寄せる。日本語文字そのものは変換しない。 */
    private static String toHalfWidth(String value) {
        StringBuilder builder = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            // 名前の間の空白は、全角ではなく半角スペースとして保存する。
            if (c == '\u3000') {
                builder.append(' ');
            } else if (c >= '\uFF01' && c <= '\uFF5E') {
                builder.append((char) (c - 0xFEE0));
            } else {
                builder.append(c);
            }
        }

        return builder.toString();
    }
}
