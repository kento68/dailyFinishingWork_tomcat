package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Arrays;

/** 品番・作業内容・勤務区分・基本情報の担当者単位の、月次・年間仕上げ実績を保持する。 */
public class AnalysisRow {

    // finishinginfoの品番・品名・作業内容と、baseworkinfoの勤務区分・担当者を表示用に保持する。
    private final String partnumber;
    private final String productname;
    private final String workdetails;
    private final String workinghours;
    private final String workerName;
    // 配列の添字は月次では日、年間では月。良品数・不良数・時間(h)を期間別に保持する。
    private final long[] good;
    private final long[] defects;
    private final BigDecimal[] hours;
    // 数量0の登録実績と未登録日を区別し、未登録日のセルだけハイフンで表示する。
    private final boolean[] present;

    /** 日付を添字1～月末で保持する。添字0は日別値には使わない。 */
    public AnalysisRow(String partnumber, String productname, String workdetails,
            String workinghours, String workerName, YearMonth month) {
        this(partnumber, productname, workdetails, workinghours, workerName, month.lengthOfMonth());
    }

    /** 月次は日数、年間は12か月を確保する。添字0の合計計算は共通で使用する。 */
    public AnalysisRow(String partnumber, String productname, String workdetails,
            String workinghours, String workerName, int periodCount) {
        this.partnumber = partnumber;
        this.productname = productname;
        this.workdetails = workdetails;
        this.workinghours = workinghours;
        this.workerName = workerName;
        good = new long[periodCount + 1];
        defects = new long[good.length];
        hours = new BigDecimal[good.length];
        Arrays.fill(hours, BigDecimal.ZERO);
        present = new boolean[good.length];
    }

    /** SQL日別集計を加算する。数量0の実績も存在フラグを立て、実績なしと区別する。 */
    public void add(int day, long goodCount, long defectCount, BigDecimal workHours) {
        // 対象月に存在しない日は加算せず、日別配列の範囲外アクセスを防ぐ。
        if (day < 1 || day >= good.length) {
            return;
        }
        good[day] += goodCount;
        defects[day] += defectCount;
        // SQL集計の工数がNULLでも、数量の集計を継続できるよう時間0として扱う。
        hours[day] = hours[day].add(workHours == null ? BigDecimal.ZERO : workHours);
        present[day] = true;
    }

    // analysis.jspの左側固定列へ、DAOの集計単位をそのまま渡す。
    public String getPartnumber() {
        return partnumber;
    }

    public String getProductname() {
        return productname;
    }

    public String getWorkdetails() {
        return workdetails;
    }

    public String getWorkinghours() {
        return workinghours;
    }

    public String getWorkerName() {
        return workerName;
    }

    /** 指定した日に実績がある場合true。月合計を示すday=0は日別の存在判定対象外。 */
    public boolean hasData(int day) {
        return day > 0 && day < present.length && present[day];
    }

    /** day=0は月・年合計。それ以外の範囲外は0を返して配列例外を防ぐ。 */
    public long getGood(int day) {
        return count(good, day);
    }

    public long getDefects(int day) {
        return count(defects, day);
    }

    /** 仕上げ数は良品数と不良数の合計。率と分/本の共通の分母として使用する。 */
    public long getFinished(int day) {
        return getGood(day) + getDefects(day);
    }

    /** 日別数量を返す。day=0のときだけ対象月の全日を合算する。 */
    private long count(long[] values, int day) {
        return day == 0 ? Arrays.stream(values).sum()
                : day > 0 && day < values.length ? values[day] : 0;
    }

    /** 作業時間を時間(h)単位で返す。day=0は月・年合計、範囲外は0。 */
    public BigDecimal getHours(int day) {
        if (day == 0) {
            return Arrays.stream(hours).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        return day > 0 && day < hours.length ? hours[day] : BigDecimal.ZERO;
    }

    /** 不良率は不良数÷仕上げ数×100。月間・年間率は各期間の率の平均でなく合計数量から計算する。 */
    public BigDecimal getDefectRate(int day) {
        return divide(BigDecimal.valueOf(getDefects(day)).multiply(BigDecimal.valueOf(100)), getFinished(day));
    }

    /** 分/本は時間×60÷仕上げ数。月間・年間値も合計工数・合計数量で算出する。 */
    public BigDecimal getMinutesPerPiece(int day) {
        return divide(getHours(day).multiply(BigDecimal.valueOf(60)), getFinished(day));
    }

    /** 分母0の除算を避け、小数第3位を四捨五入する。計算不能時の画面表示はJSP側で判断する。 */
    private BigDecimal divide(BigDecimal numerator, long denominator) {
        return denominator == 0 ? BigDecimal.ZERO
                : numerator.divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }
}
