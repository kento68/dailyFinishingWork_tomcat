package model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/** 品番・成形日・成形作業者で照合した工程別数量。未照合と実績0件を区別する。 */
public class ProcessDefectRow {

    // 品番・成形日・成形作業者は、成形実績と仕上げ実績の照合キー。
    public final String part;
    public final String worker;
    public final LocalDate date;

    // 成形DBおよび仕上げDBから取得した良品数・不良数の合計。
    public long moldingGood;
    public long moldingDefects;
    public long inspectionGood;
    public long inspectionDefects;

    // 数量が0でも実績が存在する場合があるため、数量と存在有無を別に保持する。
    public boolean moldingPresent;
    public boolean inspectionPresent;

    /** 照合キーを設定する。数量と存在フラグはDAOが工程別に加算・設定する。 */
    public ProcessDefectRow(String part, LocalDate date, String worker) {
        this.part = part;
        this.date = date;
        this.worker = worker;
    }

    /** 状態は工程の存在だけを示す。数量一致や検査完了とは区別する。 */
    public String getStatusKey() {
        return !moldingPresent ? "inspection" : !inspectionPresent ? "molding" : "both";
    }

    public String getStatusLabel() {
        return !moldingPresent ? "成形実績未確認" : !inspectionPresent ? "検査実績未確認" : "両工程実績あり";
    }

    /** 元実績の読取専用内訳。IDは元日報、数量はその1明細に対応する。 */
    public static class Detail {
        public String stage;
        public long recordId;
        public long reportId;
        public String workDate;
        public String work;
        public String machine;
        public String shift;
        public long good;
        public long defects;
    }

    /** 分母0は率を計算できないためハイフン。日別率の単純平均は使用しない。 */
    public static String rate(long defects, long total) {
        return total <= 0 ? "-" : BigDecimal.valueOf(defects)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                .toPlainString() + "%";
    }
}
