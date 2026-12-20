package model;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** 添付帳票から転記した品番別原価・目標（分/本）と1時間当たりの基準値。DB実績とは分離する。 */
public class AnalysisStandard {

    // propertiesの品番別設定値。cost・targetは分/本、hourlyは本/hを表す。
    private final String cost;
    private final String target;
    private final String hourly;
    /** 検証済みの基準値を保持する。空文字は「未設定」としてそのまま画面へ渡す。 */
    private AnalysisStandard(String cost, String target, String hourly) {
        this.cost = cost;
        this.target = target;
        this.hourly = hourly;
    }

    // analysis.jspの原価・目標・1時間当たりの固定列に対応する。
    public String getCost() {
        return cost;
    }

    public String getTarget() {
        return target;
    }

    public String getHourly() {
        return hourly;
    }

    /** WEB-INF内の固定基準を読み取る。空欄を0や推測値で補わず、JSPで未設定として表示する。 */
    public static Map<String, AnalysisStandard> load(InputStream input) throws IOException {
        // 設定ファイルの欠落を基準値0と誤認させず、Servletのエラー表示へ伝える。
        if (input == null) {
            throw new IOException("Analysis基準データがありません。");
        }
        Properties values = new Properties();
        // 日本語を含む設定値をUTF-8で読み、終了時は受け取った入力ストリームも閉じる。
        try (InputStreamReader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            values.load(reader);
        }
        Map<String, AnalysisStandard> result = new LinkedHashMap<>();
        for (String part : values.stringPropertyNames()) {
            // 末尾の空欄も保持し、未設定の基準値と列数不足を区別する。
            String[] fields = values.getProperty(part).split(",", -1);
            if (fields.length != 3) {
                throw new IOException("Analysis基準データの列数が不正です: " + part);
            }
            // 空欄は許可し、入力済みの値は符号なしの整数・小数だけを受け付ける。
            for (String field : fields) {
                if (!field.isEmpty() && !field.matches("[0-9]+(?:\\.[0-9]+)?")) {
                    throw new IOException("Analysis基準値が数値ではありません: " + part);
                }
            }
            result.put(part, new AnalysisStandard(fields[0], fields[1], fields[2]));
        }
        return result;
    }
}
