package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

import model.FinishingInfo;

/*
 * 仕上げ日報の仕上げ明細情報DAO。
 * 親テーブルbaseworkinfoに紐づくA/B/C/D/E/Fの明細取得、登録、更新、削除をここに集約する。
 */
public class FinishingInfoDAO {

    private Connection db;
    private PreparedStatement ps;
    private ResultSet rs;

    // JNDI経由でTomcat管理のDB接続を取得する。
    private void getConnection() throws NamingException, SQLException {
        Context context = new InitialContext();
        DataSource ds = (DataSource) context.lookup("java:comp/env/jdbc/jsp");
        this.db = ds.getConnection();
    }

    // DB操作後のリソース解放。各メソッドのfinallyから呼ぶ。
    private void disconnect() {
        // ResultSetやStatementのcloseに失敗しても、後続の接続返却を必ず試みる。
        // 接続がプールへ戻らないと、更新ボタン押下後のリクエストが接続待ちになる。
        try {
            if (rs != null) {
                rs.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        } finally {
            rs = null;
        }

        try {
            if (ps != null) {
                ps.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        } finally {
            ps = null;
        }

        try {
            if (db != null) {
                db.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        } finally {
            // DAOを同じリクエスト内で再利用する場合も、以前の接続を参照させない。
            db = null;
        }
    }

    // 日付未入力の一時保存でも登録できるよう、空文字はSQL NULLとして扱う。
    private void setDateStringOrNull(PreparedStatement ps, int index, String value) throws SQLException {
        if (value == null || value.trim().equals("")) {
            ps.setNull(index, Types.DATE);
            return;
        }

        String normalizedValue = value.trim().replace("/", "-");

        try {
            ps.setDate(index, java.sql.Date.valueOf(normalizedValue));
        } catch (IllegalArgumentException e) {
            ps.setString(index, value.trim());
        }
    }

    // DBの日付を画面表示用 yyyy/MM/dd 形式へ変換する。
    private String toDateString(java.sql.Date value) {
        if (value == null) {
            return "";
        }

        DateFormat dateFormat = new SimpleDateFormat("yyyy/MM/dd");
        return dateFormat.format(value);
    }

    // 親IDに紐づく仕上げ明細をA～F順で取得する。
    public List<FinishingInfo> findAll(int baseworkinfoId) {

        List<FinishingInfo> finishingInfoList = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT * FROM finishinginfo " +
                    "WHERE baseworkinfo_id=? " +
                    "ORDER BY FIELD(columnlabel, 'A', 'B', 'C', 'D', 'E', 'F'), id"
            );

            ps.setInt(1, baseworkinfoId);
            rs = ps.executeQuery();

            while (rs.next()) {
                FinishingInfo finishingInfo = createFinishingInfoFromResultSet(rs);
                finishingInfoList.add(finishingInfo);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return finishingInfoList;
    }

    // ID指定で仕上げ明細を1件取得する。
    public FinishingInfo findOne(int id) {

        FinishingInfo finishingInfo = null;

        try {
            this.getConnection();

            ps = db.prepareStatement("SELECT * FROM finishinginfo WHERE id=?");
            ps.setInt(1, id);
            rs = ps.executeQuery();

            if (rs.next()) {
                finishingInfo = createFinishingInfoFromResultSet(rs);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return finishingInfo;
    }

    // ResultSetからFinishingInfoモデルを生成する共通処理。
    private FinishingInfo createFinishingInfoFromResultSet(ResultSet rs) throws SQLException {

        int id = rs.getInt("id");
        int baseworkinfoId = rs.getInt("baseworkinfo_id");

        String columnlabel = rs.getString("columnlabel");
        String workdetails = rs.getString("workdetails");
        String worker = rs.getString("worker");
        String partnumber = rs.getString("partnumber");
        String productname = rs.getString("productname");
        String moldingdate = toDateString(rs.getDate("moldingdate"));

        int goodquantity = rs.getInt("goodquantity");
        int totalnumberdefects = rs.getInt("totalnumberdefects");

        String defectclassificationcode1 = rs.getString("defectclassificationcode1");
        int numberdefects1 = rs.getInt("numberdefects1");

        String defectclassificationcode2 = rs.getString("defectclassificationcode2");
        int numberdefects2 = rs.getInt("numberdefects2");

        String defectclassificationcode3 = rs.getString("defectclassificationcode3");
        int numberdefects3 = rs.getInt("numberdefects3");

        String defectclassificationcode4 = rs.getString("defectclassificationcode4");
        int numberdefects4 = rs.getInt("numberdefects4");

        String defectclassificationcode5 = rs.getString("defectclassificationcode5");
        int numberdefects5 = rs.getInt("numberdefects5");

        String defectclassificationcode6 = rs.getString("defectclassificationcode6");
        int numberdefects6 = rs.getInt("numberdefects6");

        int total = rs.getInt("total");
        float worktime = rs.getFloat("worktime");

        return new FinishingInfo(
                id, baseworkinfoId, columnlabel, workdetails,
                worker, partnumber, productname, moldingdate,
                goodquantity, totalnumberdefects,
                defectclassificationcode1, numberdefects1,
                defectclassificationcode2, numberdefects2,
                defectclassificationcode3, numberdefects3,
                defectclassificationcode4, numberdefects4,
                defectclassificationcode5, numberdefects5,
                defectclassificationcode6, numberdefects6,
                total, worktime
        );
    }

    // 仕上げ明細を1件登録する。登録後、採番IDをFinishingInfoへ戻す。
    public boolean insertOne(FinishingInfo finishingInfo) {

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "INSERT INTO finishinginfo(" +
                    "baseworkinfo_id,columnlabel,workdetails,worker,partnumber,productname,moldingdate," +
                    "goodquantity,totalnumberdefects," +
                    "defectclassificationcode1,numberdefects1," +
                    "defectclassificationcode2,numberdefects2," +
                    "defectclassificationcode3,numberdefects3," +
                    "defectclassificationcode4,numberdefects4," +
                    "defectclassificationcode5,numberdefects5," +
                    "defectclassificationcode6,numberdefects6," +
                    "total,worktime" +
                    ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );

            setInsertOrUpdateParameters(ps, finishingInfo, false);

            int result = ps.executeUpdate();

            if (result != 1) {
                return false;
            }

            try (ResultSet generatedKeys = ps.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    int generatedId = generatedKeys.getInt(1);
                    finishingInfo.setId(generatedId);
                    System.out.println("finishinginfo の生成ID: " + generatedId);
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        } catch (NamingException e) {
            e.printStackTrace();
            return false;
        } finally {
            this.disconnect();
        }

        return true;
    }

    // 仕上げ明細一覧をまとめて登録する。親登録後、A～Fを1回のDB接続で登録して更新時の接続待ちを抑える。
    public boolean insertAll(List<FinishingInfo> finishingInfoList) {

        if (finishingInfoList == null) {
            return true;
        }

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "INSERT INTO finishinginfo(" +
                    "baseworkinfo_id,columnlabel,workdetails,worker,partnumber,productname,moldingdate," +
                    "goodquantity,totalnumberdefects," +
                    "defectclassificationcode1,numberdefects1," +
                    "defectclassificationcode2,numberdefects2," +
                    "defectclassificationcode3,numberdefects3," +
                    "defectclassificationcode4,numberdefects4," +
                    "defectclassificationcode5,numberdefects5," +
                    "defectclassificationcode6,numberdefects6," +
                    "total,worktime" +
                    ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"
            );

            for (FinishingInfo finishingInfo : finishingInfoList) {
                // A～F各行の保存値を同じPreparedStatementへ設定し、まとめてDBへ送る。
                setInsertOrUpdateParameters(ps, finishingInfo, false);
                ps.addBatch();
            }

            int[] results = ps.executeBatch();

            for (int result : results) {
                if (result == Statement.EXECUTE_FAILED) {
                    return false;
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        } catch (NamingException e) {
            e.printStackTrace();
            return false;
        } finally {
            this.disconnect();
        }

        return true;
    }

    // 仕上げ明細を1件更新する。
    public boolean updateOne(FinishingInfo finishingInfo) {

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "UPDATE finishinginfo SET " +
                    "baseworkinfo_id=?,columnlabel=?,workdetails=?,worker=?,partnumber=?,productname=?,moldingdate=?," +
                    "goodquantity=?,totalnumberdefects=?," +
                    "defectclassificationcode1=?,numberdefects1=?," +
                    "defectclassificationcode2=?,numberdefects2=?," +
                    "defectclassificationcode3=?,numberdefects3=?," +
                    "defectclassificationcode4=?,numberdefects4=?," +
                    "defectclassificationcode5=?,numberdefects5=?," +
                    "defectclassificationcode6=?,numberdefects6=?," +
                    "total=?,worktime=? " +
                    "WHERE id=?"
            );

            setInsertOrUpdateParameters(ps, finishingInfo, true);

            int result = ps.executeUpdate();

            if (result != 1) {
                return false;
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        } catch (NamingException e) {
            e.printStackTrace();
            return false;
        } finally {
            this.disconnect();
        }

        return true;
    }

    // 登録・更新で共通するPreparedStatementへの値設定処理。
    private void setInsertOrUpdateParameters(
            PreparedStatement ps, FinishingInfo finishingInfo, boolean includeId
    ) throws SQLException {

        ps.setInt(1, finishingInfo.getBaseworkinfoId());
        ps.setString(2, finishingInfo.getColumnlabel());
        ps.setString(3, finishingInfo.getWorkdetails());
        ps.setString(4, finishingInfo.getWorker());
        ps.setString(5, finishingInfo.getPartnumber());
        ps.setString(6, finishingInfo.getProductname());
        setDateStringOrNull(ps, 7, finishingInfo.getMoldingdate());

        ps.setInt(8, finishingInfo.getGoodquantity());
        ps.setInt(9, finishingInfo.getTotalnumberdefects());

        ps.setString(10, finishingInfo.getDefectclassificationcode1());
        ps.setInt(11, finishingInfo.getNumberdefects1());

        ps.setString(12, finishingInfo.getDefectclassificationcode2());
        ps.setInt(13, finishingInfo.getNumberdefects2());

        ps.setString(14, finishingInfo.getDefectclassificationcode3());
        ps.setInt(15, finishingInfo.getNumberdefects3());

        ps.setString(16, finishingInfo.getDefectclassificationcode4());
        ps.setInt(17, finishingInfo.getNumberdefects4());

        ps.setString(18, finishingInfo.getDefectclassificationcode5());
        ps.setInt(19, finishingInfo.getNumberdefects5());

        ps.setString(20, finishingInfo.getDefectclassificationcode6());
        ps.setInt(21, finishingInfo.getNumberdefects6());

        ps.setInt(22, finishingInfo.getTotal());
        ps.setFloat(23, finishingInfo.getWorktime());

        if (includeId) {
            ps.setInt(24, finishingInfo.getId());
        }
    }

    // 親IDに紐づく仕上げ明細を削除する。更新時にA～Fを再登録する前処理で使用する。
    public boolean deleteAll(int baseworkinfoId) {

        try {
            this.getConnection();

            ps = db.prepareStatement("DELETE FROM finishinginfo WHERE baseworkinfo_id=?");
            ps.setInt(1, baseworkinfoId);

            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        } catch (NamingException e) {
            e.printStackTrace();
            return false;
        } finally {
            this.disconnect();
        }

        return true;
    }

    // 仕上げ明細を1件削除する。
    public boolean deleteOne(int id) {

        try {
            this.getConnection();

            ps = db.prepareStatement("DELETE FROM finishinginfo WHERE id=?");
            ps.setInt(1, id);

            int result = ps.executeUpdate();

            if (result != 1) {
                return false;
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        } catch (NamingException e) {
            e.printStackTrace();
            return false;
        } finally {
            this.disconnect();
        }

        return true;
    }
}
