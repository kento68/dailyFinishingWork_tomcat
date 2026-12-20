package dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.YearMonth;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;
import model.AnalysisRow;

/** 既存の親日報と仕上げ明細を参照し、承認済み実績だけをSQLで日別集計する読取専用DAO。 */
public class AnalysisDAO {
    // 担当者はbaseworkinfo.workmannumberに名前で保存されている（フォームのoption valueも名前）。
    // ユーザーマスタへのJOINは不要。同姓同名や重複マスタによる数量の二重計上を防ぐ。
    // 品名は表示用に1件化し、品名の表記差で指定された集計単位を分割しない。
    private static final String SQL =
            "SELECT DATE(b.workperformancedate) AS work_date, "
            + "COALESCE(f.partnumber, '') AS partnumber, MAX(COALESCE(f.productname, '')) AS productname, "
            + "COALESCE(f.workdetails, '') AS workdetails, COALESCE(b.workinghours, '') AS workinghours, "
            + "COALESCE(b.workmannumber, '') AS worker_name, "
            + "SUM(COALESCE(f.goodquantity, 0)) AS good_count, "
            + "SUM(COALESCE(f.totalnumberdefects, 0)) AS defect_count, "
            + "SUM(CAST(COALESCE(f.worktime, 0) AS DECIMAL(20,6))) AS work_hours "
            + "FROM baseworkinfo b INNER JOIN finishinginfo f ON f.baseworkinfo_id=b.id "
            + "WHERE b.status=? AND b.workperformancedate>=? AND b.workperformancedate<? "
            + "AND TRIM(COALESCE(f.partnumber, ''))<>'' "
            + "GROUP BY DATE(b.workperformancedate), COALESCE(f.partnumber, ''), "
            + "COALESCE(f.workdetails, ''), COALESCE(b.workinghours, ''), COALESCE(b.workmannumber, '') "
            + "ORDER BY partnumber, workdetails, "
            + "CASE workinghours WHEN '日勤' THEN 1 WHEN '夜勤' THEN 2 ELSE 3 END, "
            + "workinghours, worker_name, work_date DESC";

    /** 既存JNDIを利用し、起動時にはDB接続せず画面要求時だけ集計する。 */
    public List<AnalysisRow> findMonthlyAnalysis(YearMonth month) throws SQLException, NamingException {
        return findAnalysis(month.atDay(1), month.plusMonths(1).atDay(1), month.lengthOfMonth(), false);
    }

    /** 年初以上・翌年初未満の承認済み実績を1～12月へ集計する。 */
    public List<AnalysisRow> findAnnualAnalysis(int year) throws SQLException, NamingException {
        LocalDate start = LocalDate.of(year, 1, 1);
        return findAnalysis(start, start.plusYears(1), 12, true);
    }

    /** 接続と承認条件は月次・年間で共通とし、CSVや登録処理には影響させない。 */
    private List<AnalysisRow> findAnalysis(LocalDate start, LocalDate end, int periods, boolean annual)
            throws SQLException, NamingException {
        InitialContext context = new InitialContext();
        DataSource source;
        try {
            source = (DataSource) context.lookup("java:comp/env/jdbc/jsp");
        } finally {
            context.close();
        }
        try (Connection connection = source.getConnection()) {
            return findAnalysis(connection, start, end, periods, annual);
        }
    }

    /** 接続の所有者は呼出側。日付は月初以上・翌月初未満として時刻付きデータも漏らさない。 */
    public List<AnalysisRow> findMonthlyAnalysis(Connection connection, YearMonth month) throws SQLException {
        return findAnalysis(connection, month.atDay(1), month.plusMonths(1).atDay(1),
                month.lengthOfMonth(), false);
    }

    /** 日・月の単位だけを切り替える。SQL条件値は必ずバインドし、境界日の取りこぼしを防ぐ。 */
    public List<AnalysisRow> findAnalysis(Connection connection, LocalDate start, LocalDate end,
            int periods, boolean annual) throws SQLException {
        String periodSql = SQL.replace("DATE(b.workperformancedate)",
                annual ? "MONTH(b.workperformancedate)" : "DAY(b.workperformancedate)")
                .replace("work_date", "period_no");
        Map<List<String>, AnalysisRow> rows = new LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(periodSql)) {
            statement.setString(1, "承認");
            statement.setDate(2, Date.valueOf(start));
            statement.setDate(3, Date.valueOf(end));
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    String part = rs.getString("partnumber");
                    String work = rs.getString("workdetails");
                    String shift = rs.getString("workinghours");
                    String worker = rs.getString("worker_name");
                    // 文字列連結キーではなく値のリストを使い、区切り文字混入による衝突を防ぐ。
                    List<String> key = List.of(part, work, shift, worker);
                    AnalysisRow row = rows.get(key);
                    if (row == null) {
                        row = new AnalysisRow(part, rs.getString("productname"), work, shift, worker, periods);
                        rows.put(key, row);
                    }
                    row.add(rs.getInt("period_no"),
                            rs.getLong("good_count"), rs.getLong("defect_count"), rs.getBigDecimal("work_hours"));
                }
            }
        }
        return new ArrayList<>(rows.values());
    }
}
