package dao;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

import model.BaseWorkInfo;

/*
 * 製品情報マスタのDAO。
 * factory_part_master.partsの品番・品名の登録/検索/CSV出力をここに集約する。
 */
public class BaseWorkDAO {

    // 工場別マスタへ切り替える。画面・Modelの項目名と既存のJNDI接続は維持する。
    private static final String PRODUCT_COMPONENT_TABLE = "factory_part_master.parts";

    // 仕上げ日報は滋賀工場のゴムだけを扱う。一覧・候補・件数・更新・削除に共通適用する。
    // 固定の業務区分なのでSQL定数とし、画面から受け取る値は従来どおりPreparedStatementへ渡す。
    private static final String PRODUCT_COMPONENT_SCOPE = "factory='滋賀工場' AND category='ゴム'";

    private Connection db;
    private PreparedStatement ps;
    private ResultSet rs;

    // CSVの出力先。環境ごとの既定フォルダへ出力し、画面側の処理仕様は共通化する。
    private static final String DOWNLOAD_DIRECTORY =
            "/var/samba/Data_Transfer/DailyFinishingWork_tomcat/Download_Files";

    // JNDIでTomcatのDataSourceを取得する。各DAOで同じ jdbc/jsp を参照する。
    private void getConnection() throws NamingException, SQLException {
        Context context = new InitialContext();
        DataSource ds = (DataSource) context.lookup("java:comp/env/jdbc/jsp");
        this.db = ds.getConnection();
    }

    // DB関連リソースを閉じる共通後処理。finallyから必ず呼ぶ。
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

    // 滋賀工場・ゴムの製品情報マスタを全件取得する。一覧画面では品番・品名を表示する。
    public List<BaseWorkInfo> findAll() {

        List<BaseWorkInfo> baseworklist = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT id, partnumber, productname FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " " +
                    "ORDER BY partnumber ASC, productname ASC, id ASC"
            );

            rs = ps.executeQuery();

            while (rs.next()) {

                int id = rs.getInt("id");
                String partnumber = rs.getString("partnumber");
                String productname = rs.getString("productname");

                BaseWorkInfo productcomponentinfo = new BaseWorkInfo(
                        id,
                        partnumber,
                        productname
                );

                baseworklist.add(productcomponentinfo);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return baseworklist;
    }

    // ResultSetの1行を製品情報マスタ一覧用Modelへ変換する。ページング取得でも同じ変換を使う。
    private BaseWorkInfo toBaseWorkInfo(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String partnumber = rs.getString("partnumber");
        String productname = rs.getString("productname");

        return new BaseWorkInfo(
                id,
                partnumber,
                productname
        );
    }

    // 製品情報マスタの総件数を取得する。ページ数計算に使用する。
    public int countAll() {
        int count = 0;

        try {
            this.getConnection();

            ps = db.prepareStatement("SELECT COUNT(*) FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE);
            rs = ps.executeQuery();

            if (rs.next()) {
                count = rs.getInt(1);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return count;
    }

    // 検索条件に一致する製品情報マスタの総件数を取得する。
    public int countSearch(String search) {
        int count = 0;

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT COUNT(*) FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " " +
                    "AND (partnumber LIKE ? OR productname LIKE ?)"
            );

            String pattern = "%" + search + "%";
            ps.setString(1, pattern);
            ps.setString(2, pattern);

            rs = ps.executeQuery();

            if (rs.next()) {
                count = rs.getInt(1);
            }

        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return count;
    }

    // 製品情報マスタ一覧を指定ページ分だけ取得する。初期表示やページ移動時の負荷を抑える。
    public List<BaseWorkInfo> findPage(int limit, int offset) {
        List<BaseWorkInfo> baseworklist = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT id, partnumber, productname FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " " +
                    "ORDER BY partnumber ASC, productname ASC, id ASC LIMIT ? OFFSET ?"
            );
            ps.setInt(1, limit);
            ps.setInt(2, offset);

            rs = ps.executeQuery();

            while (rs.next()) {
                baseworklist.add(toBaseWorkInfo(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return baseworklist;
    }

    // 検索条件に一致する製品情報マスタ一覧を指定ページ分だけ取得する。
    public List<BaseWorkInfo> searchPage(String search, int limit, int offset) {
        List<BaseWorkInfo> baseworklist = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT id, partnumber, productname FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " " +
                    "AND (partnumber LIKE ? OR productname LIKE ?) " +
                    "ORDER BY partnumber ASC, productname ASC, id ASC LIMIT ? OFFSET ?"
            );

            String pattern = "%" + search + "%";
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setInt(3, limit);
            ps.setInt(4, offset);

            rs = ps.executeQuery();

            while (rs.next()) {
                baseworklist.add(toBaseWorkInfo(rs));
            }

        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return baseworklist;
    }

    // 製品情報マスタを1行登録する。工場・区分を滋賀工場・ゴムに固定して品番・品名を保存する。
    public boolean insertOne(BaseWorkInfo productcomponentinfo) {

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "INSERT INTO " + PRODUCT_COMPONENT_TABLE + "(" +
                    "factory,category,partnumber,productname" +
                    ") VALUES('滋賀工場','ゴム',?,?)"
            );

            ps.setString(1, productcomponentinfo.getPartnumber());
            ps.setString(2, productcomponentinfo.getProductname());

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

    // ID指定で製品情報マスタを1行取得する。更新画面や削除処理で使用する。
    public BaseWorkInfo findOne(int id) {

        BaseWorkInfo productcomponentinfo = null;

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT id, partnumber, productname FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " AND id = ?"
            );

            ps.setInt(1, id);
            rs = ps.executeQuery();

            if (rs.next()) {

                String partnumber = rs.getString("partnumber");
                String productname = rs.getString("productname");

                productcomponentinfo = new BaseWorkInfo(
                        id,
                        partnumber,
                        productname
                );
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return productcomponentinfo;
    }

    // ID指定で製品情報を1行更新する。
    public boolean updateOne(BaseWorkInfo productcomponentinfo) {

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "UPDATE " + PRODUCT_COMPONENT_TABLE + " SET " +
                    "partnumber=?,productname=? " +
                    "WHERE " + PRODUCT_COMPONENT_SCOPE + " AND id=?"
            );

            ps.setString(1, productcomponentinfo.getPartnumber());
            ps.setString(2, productcomponentinfo.getProductname());
            ps.setInt(3, productcomponentinfo.getId());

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

    // 品番・品名を部分一致検索する。
    public List<BaseWorkInfo> searchOne(String search) {

        List<BaseWorkInfo> productcomponentinfolist = new ArrayList<>();

        try {
            this.getConnection();

            String[] columns = {
                    "partnumber",
                    "productname"
            };

            StringBuilder sql = new StringBuilder("SELECT id, partnumber, productname FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " AND (");
            sql.append(String.join(" LIKE ? OR ", columns)).append(" LIKE ?)");
            sql.append(" ORDER BY partnumber ASC, productname ASC, id ASC");

            ps = db.prepareStatement(sql.toString());

            String pattern = "%" + search + "%";

            for (int i = 1; i <= columns.length; i++) {
                ps.setString(i, pattern);
            }

            rs = ps.executeQuery();

            while (rs.next()) {

                int id = rs.getInt("id");
                String partnumber = rs.getString("partnumber");
                String productname = rs.getString("productname");

                BaseWorkInfo productcomponentinfo = new BaseWorkInfo(
                        id,
                        partnumber,
                        productname
                );

                productcomponentinfolist.add(productcomponentinfo);
            }

        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return productcomponentinfolist;
    }

    // ID指定で1行だけ削除する低レベル処理。
    public boolean deleteOne(int id) {

        try {
            this.getConnection();

            ps = db.prepareStatement("DELETE FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " AND id=?");
            ps.setInt(1, id);

            int result = ps.executeUpdate();

            if (result != 1) {
                return false;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return true;
    }

    // 一覧の代表IDから品番・品名を取得し、同じ製品情報を削除する。
    public boolean deleteGroupByRepresentativeId(int id) {
        BaseWorkInfo productcomponentinfo = findOne(id);

        if (productcomponentinfo == null) {
            return false;
        }

        deleteByProduct(
                productcomponentinfo.getPartnumber(),
                productcomponentinfo.getProductname()
        );

        return true;
    }

    // 日報フォームの品番プルダウン用に、重複しない品番だけを取得する。
    public List<BaseWorkInfo> selectPartNumber() {
        return selectPartNumber(false);
    }

    // 日報の区分に応じて滋賀工場の候補を取得する。既存呼出しはゴムを維持する。
    public List<BaseWorkInfo> selectPartNumber(boolean resinGroup) {

        List<BaseWorkInfo> partnumberList = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT DISTINCT TRIM(partnumber) AS partnumber " +
                    "FROM " + PRODUCT_COMPONENT_TABLE + " WHERE factory='滋賀工場' AND category=? " +
                    "AND partnumber IS NOT NULL " +
                    "AND TRIM(partnumber) <> '' " +
                    "ORDER BY partnumber ASC"
            );

            ps.setString(1, resinGroup ? "樹脂" : "ゴム");
            rs = ps.executeQuery();

            while (rs.next()) {
                BaseWorkInfo productcomponentinfo = new BaseWorkInfo();

                productcomponentinfo.setPartnumber(rs.getString("partnumber"));

                partnumberList.add(productcomponentinfo);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return partnumberList;
    }

    // 選択された品番に紐づく品名候補を取得する。日報フォームのAjaxで使用する。
    public List<BaseWorkInfo> selectPartName(String partnumber) {
        return selectPartName(partnumber, false);
    }

    // 同じ品番でも他区分の品名が混ざらないよう、品名候補にも工場・区分を適用する。
    public List<BaseWorkInfo> selectPartName(String partnumber, boolean resinGroup) {

        List<BaseWorkInfo> productnameList = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT DISTINCT TRIM(productname) AS productname " +
                    "FROM " + PRODUCT_COMPONENT_TABLE + " WHERE factory='滋賀工場' AND category=? " +
                    "AND TRIM(partnumber) = TRIM(?) " +
                    "AND productname IS NOT NULL " +
                    "AND TRIM(productname) <> '' " +
                    "ORDER BY productname ASC"
            );

            ps.setString(2, partnumber);
            ps.setString(1, resinGroup ? "樹脂" : "ゴム");
            rs = ps.executeQuery();

            while (rs.next()) {
                BaseWorkInfo productcomponentinfo = new BaseWorkInfo();

                productcomponentinfo.setProductname(rs.getString("productname"));

                productnameList.add(productcomponentinfo);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return productnameList;
    }

    // 品番・品名が同じ製品情報を取得する。更新/削除/CSVで共通利用する。
    public List<BaseWorkInfo> findByProduct(
            String partnumber,
            String productname
    ) {

        List<BaseWorkInfo> list = new ArrayList<>();

        try {
            this.getConnection();

            String sql =
                    "SELECT id, partnumber, productname FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " "
                  + "AND partnumber = ? "
                  + "AND productname = ? "
                  + "ORDER BY id ASC";

            ps = db.prepareStatement(sql);
            ps.setString(1, partnumber);
            ps.setString(2, productname);

            rs = ps.executeQuery();

            while (rs.next()) {
                BaseWorkInfo info = new BaseWorkInfo(
                        rs.getInt("id"),
                        rs.getString("partnumber"),
                        rs.getString("productname")
                );

                list.add(info);
            }

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return list;
    }

    // 品番・品名が同じ製品情報をまとめて削除する。
    public void deleteByProduct(
            String partnumber,
            String productname
    ) {

        try {
            this.getConnection();

            String sql =
                    "DELETE FROM " + PRODUCT_COMPONENT_TABLE + " WHERE " + PRODUCT_COMPONENT_SCOPE + " "
                  + "AND partnumber = ? "
                  + "AND productname = ?";

            ps = db.prepareStatement(sql);
            ps.setString(1, partnumber);
            ps.setString(2, productname);

            ps.executeUpdate();

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }
    }

    // 一覧の代表IDから同じ製品情報をCSV出力する。
    public boolean downloadOne(int id) {
        List<BaseWorkInfo> list = findComponentGroupByRepresentativeId(id);
        return writeProductComponentCsv(list);
    }

    // 選択された代表IDごとに製品情報を取得し、1つのCSVへまとめて出力する。
    public boolean downloadSelected(String[] selectedIds) {

        List<BaseWorkInfo> downloadList = new ArrayList<>();

        if (selectedIds != null) {
            for (String idStr : selectedIds) {
                try {
                    // チェックボックスの値は代表ID。そこから同じ製品情報へ展開する。
                    int id = Integer.parseInt(idStr);
                    downloadList.addAll(findComponentGroupByRepresentativeId(id));
                } catch (NumberFormatException e) {
                    System.err.println("ERROR : ID変換エラー = " + idStr);
                }
            }
        }

        return writeProductComponentCsv(downloadList);
    }

    // 代表IDの1行から品番・品名を取り出し、同一製品情報を取得する。
    private List<BaseWorkInfo> findComponentGroupByRepresentativeId(int id) {

        BaseWorkInfo representative = findOne(id);

        if (representative == null) {
            return new ArrayList<>();
        }

        return findByProduct(
                representative.getPartnumber(),
                representative.getProductname()
        );
    }

    // 製品情報CSVをサーバー側既定フォルダへShift-JISで出力する。
    private boolean writeProductComponentCsv(List<BaseWorkInfo> list) {

        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss");
        String currentDateAndTime = sdf.format(new Date());
        String fileName = "BaseWorkList " + currentDateAndTime + ".csv";

        //<!-- UM425QA-KIR915W -->
        //<!-- DESKTOP-KBUH9GC -->
        //<!-- String filePath = "."+ fileName; -->

        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- String filePath = "/var/samba/Data_Transfer/DailyFinishingWork_tomcat/Download_Files/"+ fileName; -->

        try (PrintWriter csvWriter = new PrintWriter(buildDownloadFilePath(fileName), "Shift-JIS")) {
            writeCsvRow(
                    csvWriter,
                    "品番",
                    "品名"
            );

            // 各製品情報行をCSVへ出力する。
            for (BaseWorkInfo item : list) {
                writeCsvRow(
                        csvWriter,
                        item.getPartnumber(),
                        item.getProductname()
                );
            }

        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }

        return true;
    }

    // CSV出力先フォルダを確認し、存在しない場合は作成してからファイルパスを返す。
    private String buildDownloadFilePath(String fileName) throws IOException {
        File downloadDirectory = new File(DOWNLOAD_DIRECTORY);

        if (!downloadDirectory.exists() && !downloadDirectory.mkdirs()) {
            throw new IOException("CSV出力先フォルダを作成できません: " + DOWNLOAD_DIRECTORY);
        }

        if (!downloadDirectory.isDirectory()) {
            throw new IOException("CSV出力先がフォルダではありません: " + DOWNLOAD_DIRECTORY);
        }

        return new File(downloadDirectory, fileName).getAbsolutePath();
    }

    // CSV 1行分を書き込む。列数が増えても呼び出し側の配列だけで済むようにする。
    private void writeCsvRow(PrintWriter writer, String... values) {

        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                writer.append(",");
            }

            writer.append(toCsvValue(values[i]));
        }

        writer.append("\r\n");
    }

    // カンマ・ダブルクォート・改行を含む値をCSV仕様に合わせてエスケープする。
    private String toCsvValue(String value) {

        if (value == null) {
            return "";
        }

        String escaped = value.replace("\"", "\"\"");

        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\r") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }

        return escaped;
    }
}
