package dao;

import java.sql.*;
import java.time.YearMonth;
import java.util.*;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import model.ProcessDefectRow;

/** 成形全実績と承認済み仕上げを独立集計し、多対多JOINによる二重計上を防止する。 */
public class ProcessDefectDAO {

    // 成形側には承認状態がないため全登録実績を対象とする。同じMySQLの別スキーマを読取専用参照する。
    private static final String MOLDING = "SELECT DATE(p.workperformancedate) AS d, TRIM(p.partnumber) AS part, "
            + "COALESCE(u.name, CONCAT('#PIN:',p.workmannumber)) AS worker, "
            + "SUM(COALESCE(p.numbernodefectiveproducts,0)) AS good, SUM(COALESCE(p.totalnumberdefects,0)) AS defects "
            + "FROM dailymoldingworkg.products p LEFT JOIN ("
            + "SELECT CAST(TRIM(pin) AS UNSIGNED) AS pin, MIN(TRIM(name)) AS name FROM user_master.users "
            + "WHERE TRIM(pin) REGEXP '^[0-9]+$' GROUP BY CAST(TRIM(pin) AS UNSIGNED) "
            + "HAVING COUNT(DISTINCT TRIM(name))=1) u ON u.pin=p.workmannumber "
            + "WHERE p.workperformancedate>=? AND p.workperformancedate<? AND TRIM(COALESCE(p.partnumber,''))<>'' "
            + "GROUP BY DATE(p.workperformancedate),TRIM(p.partnumber),worker";

    // 仕上げ実績日ではなく成形日で絞る。翌月に検査された数量も元の成形月へ戻して集計する。
    // 'Cは再検査なので除外。対象工程の数量は延べ数量として合算し、実品の重複排除は行わない。
    private static final String INSPECTION = "SELECT DATE(f.moldingdate) AS d, TRIM(f.partnumber) AS part, "
            + "TRIM(COALESCE(f.worker,'')) AS worker, SUM(COALESCE(f.goodquantity,0)) AS good, "
            + "SUM(COALESCE(f.totalnumberdefects,0)) AS defects "
            + "FROM finishinginfo f JOIN baseworkinfo b ON b.id=f.baseworkinfo_id "
            + "WHERE b.status='承認' AND f.moldingdate>=? AND f.moldingdate<? "
            + "AND TRIM(COALESCE(f.partnumber,''))<>'' "
            + "AND f.workdetails IN ('A:磨き','B:バリ取り','C:検査','B+C:ﾑﾗ,ﾃｶﾘ検査','D:詰め替え') "
            + "GROUP BY DATE(f.moldingdate),TRIM(f.partnumber),TRIM(COALESCE(f.worker,''))";

    /** DB未接続・権限不足は呼出側へ伝え、誤って不良0%と表示しない。 */
    public List<ProcessDefectRow> find(YearMonth month) throws SQLException, NamingException {
        try (Connection connection = openConnection()) {
            return find(connection, month);
        }
    }

    /** 一覧・内訳で同じJNDI接続を利用する。登録更新処理は行わない。 */
    private Connection openConnection() throws SQLException, NamingException {
        InitialContext context = new InitialContext();
        DataSource source;
        try {
            source = (DataSource) context.lookup("java:comp/env/jdbc/jsp");
        } finally {
            context.close();
        }

        return source.getConnection();
    }

    /** 呼出側で接続を管理できる読取専用集計。月次の照合条件は既存のまま維持する。 */
    public List<ProcessDefectRow> find(Connection connection, YearMonth month) throws SQLException {
        // 両工程を別々に集計してから同じキーへ加算し、JOINによる数量の重複を防ぐ。
        Map<List<String>, ProcessDefectRow> rows = new LinkedHashMap<>();
        read(connection, MOLDING, month, true, rows);
        read(connection, INSPECTION, month, false, rows);

        // 表示順は成形日の降順、同日は品番・成形作業者の昇順とする。
        List<ProcessDefectRow> result = new ArrayList<>(rows.values());
        result.sort(Comparator.comparing((ProcessDefectRow r) -> r.date).reversed()
                .thenComparing(r -> r.part).thenComparing(r -> r.worker));
        return result;
    }

    /** 画面で展開した行だけの元実績を取得し、全月の明細を初期画面へ持ち込まない。 */
    public List<ProcessDefectRow.Detail> findDetails(YearMonth month, ProcessDefectRow row)
            throws SQLException, NamingException {
        try (Connection connection = openConnection()) {
            return findDetails(connection, month, row);
        }
    }

    /** 一覧と同じFROM・WHERE・担当者変換を使い、内訳と表示合計の対象を一致させる。 */
    public List<ProcessDefectRow.Detail> findDetails(Connection connection, YearMonth month,
            ProcessDefectRow row) throws SQLException {
        List<ProcessDefectRow.Detail> details = new ArrayList<>();
        if (row.moldingPresent) readDetails(connection, month, row, true, details);
        if (row.inspectionPresent) readDetails(connection, month, row, false, details);
        return details;
    }

    /** 条件値はPreparedStatementへ渡す。空の作業者は一覧の工程別キーを維持する。 */
    private void readDetails(Connection connection, YearMonth month, ProcessDefectRow row,
            boolean molding, List<ProcessDefectRow.Detail> details) throws SQLException {
        String aggregate = molding ? MOLDING : INSPECTION;
        String from = molding ? "FROM dailymoldingworkg.products" : "FROM finishinginfo";
        String columns = molding
                ? "SELECT DATE(p.workperformancedate) AS d, TRIM(p.partnumber) AS part, "
                    + "COALESCE(u.name, CONCAT('#PIN:',p.workmannumber)) AS worker, "
                    + "p.id AS record_id, p.id AS report_id, p.workperformancedate AS work_date, "
                    + "'成形' AS work, COALESCE(p.machinecode,'') AS machine, COALESCE(p.workinghours,'') AS shift, "
                    + "COALESCE(p.numbernodefectiveproducts,0) AS good, COALESCE(p.totalnumberdefects,0) AS defects "
                : "SELECT DATE(f.moldingdate) AS d, TRIM(f.partnumber) AS part, TRIM(COALESCE(f.worker,'')) AS worker, "
                    + "f.id AS record_id, b.id AS report_id, b.workperformancedate AS work_date, "
                    + "f.workdetails AS work, '' AS machine, COALESCE(b.workinghours,'') AS shift, "
                    + "COALESCE(f.goodquantity,0) AS good, COALESCE(f.totalnumberdefects,0) AS defects ";
        // 外側のGROUP BYだけを除き、成形ユーザーマスタの重複排除用GROUP BYは保持する。
        String detailSql = columns + aggregate.substring(aggregate.indexOf(from), aggregate.lastIndexOf("GROUP BY DATE"));
        String sql = "SELECT * FROM (" + detailSql + ") source_rows WHERE d=? AND part=? AND worker=? "
                + "ORDER BY work_date, report_id, record_id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setDate(1, java.sql.Date.valueOf(month.atDay(1)));
            statement.setDate(2, java.sql.Date.valueOf(month.plusMonths(1).atDay(1)));
            statement.setDate(3, java.sql.Date.valueOf(row.date));
            statement.setString(4, row.part);
            statement.setString(5, row.worker);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    ProcessDefectRow.Detail item = new ProcessDefectRow.Detail();
                    item.stage = molding ? "成形" : "仕上げ";
                    item.recordId = rs.getLong("record_id");
                    item.reportId = rs.getLong("report_id");
                    item.workDate = rs.getString("work_date");
                    item.work = rs.getString("work");
                    item.machine = rs.getString("machine");
                    item.shift = rs.getString("shift");
                    item.good = rs.getLong("good");
                    item.defects = rs.getLong("defects");
                    details.add(item);
                }
            }
        }
    }

    /** 同日・同品番・同作業者は勤務区分や機械をまたいで合算。空の作業者は工程間で照合しない。 */
    private void read(Connection connection, String sql, YearMonth month, boolean molding,
            Map<List<String>, ProcessDefectRow> rows) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            // 月初以上・翌月初未満の範囲を指定し、対象月末日の実績も含める。
            statement.setDate(1, java.sql.Date.valueOf(month.atDay(1)));
            statement.setDate(2, java.sql.Date.valueOf(month.plusMonths(1).atDay(1)));

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    String part = rs.getString("part");
                    String worker = rs.getString("worker");
                    java.time.LocalDate date = rs.getDate("d").toLocalDate();

                    // 作業者が空の場合は工程種別もキーに含め、成形と検査を誤って照合しない。
                    List<String> key = Arrays.asList(part, date.toString(), worker,
                            worker.isEmpty() ? Boolean.toString(molding) : "");
                    ProcessDefectRow row = rows.computeIfAbsent(key, k -> new ProcessDefectRow(part, date, worker));

                    if (molding) {
                        row.moldingPresent = true;
                        row.moldingGood += rs.getLong("good");
                        row.moldingDefects += rs.getLong("defects");
                    } else {
                        row.inspectionPresent = true;
                        row.inspectionGood += rs.getLong("good");
                        row.inspectionDefects += rs.getLong("defects");
                    }
                }
            }
        }
    }
}
