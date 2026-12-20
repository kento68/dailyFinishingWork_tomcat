package dao;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.Charset;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

import model.BaseWorkGInfo;
import model.FinishingInfo;

/*
 * 仕上げ日報の親情報DAO。
 * 日報一覧/詳細の取得、登録更新、削除、CSV出力をここに集約する。
 */
public class BaseWorkGDAO {

    private Connection db;
    private PreparedStatement ps;
    private ResultSet rs;

    // CSVの出力先。環境ごとの既定フォルダへ出力し、画面側の処理仕様は共通化する。
    private static final String DOWNLOAD_DIRECTORY =
            "/var/samba/Data_Transfer/DailyFinishingWork_tomcat/Download_Files";

    // ------------------------------------------------------------
    // 処理概要：仕上げ日報一覧で空白行扱いになるレコードを除外する共通条件
    // 目的　　：IDや状態だけ存在し、一覧表示に必要な実データが全て空の行を画面に表示しない
    // 注意点　：既存データは削除せず、SELECT時の表示対象からのみ除外する
    // ------------------------------------------------------------
    private static final String NOT_EMPTY_LIST_ROW_CONDITION =
            "NOT (" +
            "workperformancedate IS NULL " +
            "AND COALESCE(TRIM(arrangementnumber), '') = '' " +
            "AND COALESCE(TRIM(workinghours), '') = '' " +
            "AND COALESCE(TRIM(workmannumber), '') = '' " +
            "AND COALESCE(TRIM(approver), '') = '' " +
            "AND COALESCE(TRIM(wastesorting), '') = ''" +
            ")";

    // ------------------------------------------------------------
    // 処理概要：検索用にbaseworkinfoへ別名 b を付けた場合の空白行除外条件
    // 目的　　：子テーブル finishinginfo と結合検索する際も同じ空白除外条件を使用する
    // 注意点　：親テーブルの別名を b に固定して使用する
    // ------------------------------------------------------------
    private static final String NOT_EMPTY_LIST_ROW_CONDITION_WITH_ALIAS =
            "NOT (" +
            "b.workperformancedate IS NULL " +
            "AND COALESCE(TRIM(b.arrangementnumber), '') = '' " +
            "AND COALESCE(TRIM(b.workinghours), '') = '' " +
            "AND COALESCE(TRIM(b.workmannumber), '') = '' " +
            "AND COALESCE(TRIM(b.approver), '') = '' " +
            "AND COALESCE(TRIM(b.wastesorting), '') = ''" +
            ")";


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

    // ------------------------------------------------------------
    // 処理概要：移行前のDBでも既存日報のグループ区分を安全に読み取る
    // 目的　　：workgroup列の追加前に一覧・編集・CSV取得が例外で空になることを防ぐ
    // 注意点　：列がない場合だけ従来のゴムGとする。接続障害などのSQL例外は隠さない。
    // ------------------------------------------------------------
    private String readWorkGroup(ResultSet result) throws SQLException {
        ResultSetMetaData metadata = result.getMetaData();
        for (int i = 1; i <= metadata.getColumnCount(); i++) {
            if ("workgroup".equalsIgnoreCase(metadata.getColumnLabel(i))) {
                return result.getString(i);
            }
        }
        return BaseWorkGInfo.GROUP_RUBBER;
    }

    // ResultSetの1行を一覧表示用BaseWorkGInfoへ変換する。ページング検索でも同じ変換を使う。
    private BaseWorkGInfo toBaseWorkGInfo(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int flag = rs.getInt("flag");
        String arrangementnumber = rs.getString("arrangementnumber");
        String workinghours = rs.getString("workinghours");
        String status = rs.getString("status");
        String workperformancedate = toDateString(rs.getDate("workperformancedate"));
        String workmannumber = rs.getString("workmannumber");
        String approver = rs.getString("approver");
        String wastesorting = rs.getString("wastesorting");

        BaseWorkGInfo baseworkinfo = new BaseWorkGInfo(
                id, flag, arrangementnumber, workinghours, status,
                workperformancedate, workmannumber, approver, wastesorting
        );
        // 一覧・更新・CSV取得のいずれでも、保存されたグループ区分を復元する。
        baseworkinfo.setWorkGroup(readWorkGroup(rs));

        // 一覧の明細検索・表示で必要になるA～F明細だけ、表示対象行に限定して取得する。
        baseworkinfo.setFinishingInfoList(new FinishingInfoDAO().findAll(id));

        return baseworkinfo;
    }

    // 仕上げ日報一覧の総件数を取得する。ページ数計算に使用する。
    public int countAll() {
        int count = 0;

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT COUNT(*) FROM baseworkinfo " +
                    "WHERE " + NOT_EMPTY_LIST_ROW_CONDITION
            );

            rs = ps.executeQuery();

            if (rs.next()) {
                count = rs.getInt(1);
            }

        } catch (SQLException e) {
            // 取得失敗を0件として返さず、Servletへ伝えて一覧にエラーを表示する。
            throw new IllegalStateException("仕上げ日報一覧の取得に失敗しました。", e);
        } catch (NamingException e) {
            // 取得失敗を0件として返さず、Servletへ伝えて一覧にエラーを表示する。
            throw new IllegalStateException("仕上げ日報一覧の取得に失敗しました。", e);
        } finally {
            this.disconnect();
        }

        return count;
    }

    // 検索条件に一致する仕上げ日報の総件数を取得する。検索中のページ数計算に使用する。
    public int countSearch(String search) {
        int count = 0;

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT COUNT(DISTINCT b.id) FROM baseworkinfo b " +
                    "LEFT JOIN finishinginfo f ON b.id = f.baseworkinfo_id " +
                    "WHERE " + NOT_EMPTY_LIST_ROW_CONDITION_WITH_ALIAS + " " +
                    "AND (" +
                    "b.status LIKE ? OR " +
                    "b.arrangementnumber LIKE ? OR " +
                    "b.workinghours LIKE ? OR " +
                    "DATE_FORMAT(b.workperformancedate, '%Y/%m/%d') LIKE ? OR " +
                    "b.workmannumber LIKE ? OR " +
                    "b.approver LIKE ? OR " +
                    "b.wastesorting LIKE ? OR " +
                    "f.columnlabel LIKE ? OR " +
                    "f.workdetails LIKE ? OR " +
                    "f.partnumber LIKE ? OR " +
                    "f.productname LIKE ? OR " +
                    "DATE_FORMAT(f.moldingdate, '%Y/%m/%d') LIKE ? " +
                    ")"
            );

            String pattern = "%" + search + "%";

            for (int i = 1; i <= 12; i++) {
                ps.setString(i, pattern);
            }

            rs = ps.executeQuery();

            if (rs.next()) {
                count = rs.getInt(1);
            }

        } catch (SQLException | NamingException e) {
            // 取得失敗を0件として返さず、Servletへ伝えて一覧にエラーを表示する。
            throw new IllegalStateException("仕上げ日報一覧の取得に失敗しました。", e);
        } finally {
            this.disconnect();
        }

        return count;
    }

    // 仕上げ日報一覧を指定ページ分だけ取得する。初期表示やページ移動時の負荷を抑える。
    public List<BaseWorkGInfo> findPage(int limit, int offset) {
        List<BaseWorkGInfo> baseworkinfoList = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT * FROM baseworkinfo " +
                    "WHERE " + NOT_EMPTY_LIST_ROW_CONDITION + " " +
                    "ORDER BY id DESC LIMIT ? OFFSET ?"
            );
            ps.setInt(1, limit);
            ps.setInt(2, offset);

            rs = ps.executeQuery();

            while (rs.next()) {
                baseworkinfoList.add(toBaseWorkGInfo(rs));
            }

        } catch (SQLException e) {
            // 取得失敗を0件として返さず、Servletへ伝えて一覧にエラーを表示する。
            throw new IllegalStateException("仕上げ日報一覧の取得に失敗しました。", e);
        } catch (NamingException e) {
            // 取得失敗を0件として返さず、Servletへ伝えて一覧にエラーを表示する。
            throw new IllegalStateException("仕上げ日報一覧の取得に失敗しました。", e);
        } finally {
            this.disconnect();
        }

        return baseworkinfoList;
    }

    // 検索条件に一致する仕上げ日報一覧を指定ページ分だけ取得する。
    public List<BaseWorkGInfo> searchPage(String search, int limit, int offset) {
        List<BaseWorkGInfo> baseworkinfoList = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT DISTINCT b.* FROM baseworkinfo b " +
                    "LEFT JOIN finishinginfo f ON b.id = f.baseworkinfo_id " +
                    "WHERE " + NOT_EMPTY_LIST_ROW_CONDITION_WITH_ALIAS + " " +
                    "AND (" +
                    "b.status LIKE ? OR " +
                    "b.arrangementnumber LIKE ? OR " +
                    "b.workinghours LIKE ? OR " +
                    "DATE_FORMAT(b.workperformancedate, '%Y/%m/%d') LIKE ? OR " +
                    "b.workmannumber LIKE ? OR " +
                    "b.approver LIKE ? OR " +
                    "b.wastesorting LIKE ? OR " +
                    "f.columnlabel LIKE ? OR " +
                    "f.workdetails LIKE ? OR " +
                    "f.partnumber LIKE ? OR " +
                    "f.productname LIKE ? OR " +
                    "DATE_FORMAT(f.moldingdate, '%Y/%m/%d') LIKE ? " +
                    ") " +
                    "ORDER BY b.id DESC LIMIT ? OFFSET ?"
            );

            String pattern = "%" + search + "%";

            for (int i = 1; i <= 12; i++) {
                ps.setString(i, pattern);
            }

            ps.setInt(13, limit);
            ps.setInt(14, offset);

            rs = ps.executeQuery();

            while (rs.next()) {
                baseworkinfoList.add(toBaseWorkGInfo(rs));
            }

        } catch (SQLException | NamingException e) {
            // 取得失敗を0件として返さず、Servletへ伝えて一覧にエラーを表示する。
            throw new IllegalStateException("仕上げ日報一覧の取得に失敗しました。", e);
        } finally {
            this.disconnect();
        }

        return baseworkinfoList;
    }

    // 仕上げ日報を新しい順で全件取得する。一覧画面の基本データになる。
    public List<BaseWorkGInfo> findAll() {

        List<BaseWorkGInfo> baseworkinfoList = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT * FROM baseworkinfo " +
                    "WHERE " + NOT_EMPTY_LIST_ROW_CONDITION + " " +
                    "ORDER BY id DESC"
            );

            rs = ps.executeQuery();

            while (rs.next()) {

                int id = rs.getInt("id");
                int flag = rs.getInt("flag");
                String arrangementnumber = rs.getString("arrangementnumber");
                String workinghours = rs.getString("workinghours");
                String status = rs.getString("status");
                String workperformancedate = toDateString(rs.getDate("workperformancedate"));
                String workmannumber = rs.getString("workmannumber");
                String approver = rs.getString("approver");
                String wastesorting = rs.getString("wastesorting");

                BaseWorkGInfo baseworkinfo = new BaseWorkGInfo(
                        id, flag, arrangementnumber, workinghours, status,
                        workperformancedate, workmannumber, approver, wastesorting
                );
                // 一覧・更新・CSV取得のいずれでも、保存されたグループ区分を復元する。
                baseworkinfo.setWorkGroup(readWorkGroup(rs));

                // A～Fの仕上げ明細を親情報へ保持する。
                baseworkinfo.setFinishingInfoList(new FinishingInfoDAO().findAll(id));

                baseworkinfoList.add(baseworkinfo);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return baseworkinfoList;
    }

    // 仕上げ日報の親テーブルを登録する。登録後、採番IDをBaseWorkGInfoへ戻す。
    public boolean insertOne(BaseWorkGInfo baseworkinfo) {

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "INSERT INTO baseworkinfo(" +
                    "flag,arrangementnumber,workinghours,status,workperformancedate,workmannumber,approver,wastesorting,workgroup" +
                    ") VALUES (?,?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );

            ps.setInt(1, baseworkinfo.getFlag());
            ps.setString(2, baseworkinfo.getArrangementnumber());
            ps.setString(3, baseworkinfo.getWorkinghours());
            ps.setString(4, baseworkinfo.getStatus());
            setDateStringOrNull(ps, 5, baseworkinfo.getWorkperformancedate());
            ps.setString(6, baseworkinfo.getWorkmannumber());
            ps.setString(7, baseworkinfo.getApprover());
            ps.setString(8, baseworkinfo.getWastesorting());
            ps.setString(9, baseworkinfo.getWorkGroup());

            int result = ps.executeUpdate();

            if (result != 1) {
                return false;
            }

            try (ResultSet generatedKeys = ps.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    int generatedId = generatedKeys.getInt(1);
                    baseworkinfo.setId(generatedId);
                    System.out.println("baseworkinfo の生成ID: " + generatedId);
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

    // ID指定で仕上げ日報の親情報を1件取得する。更新画面、承認者確認、CSV単件出力で使用する。
    public BaseWorkGInfo findOne(int id) {

        BaseWorkGInfo baseworkinfo = null;

        try {
            this.getConnection();

            ps = db.prepareStatement("SELECT * FROM baseworkinfo WHERE id=?");
            ps.setInt(1, id);
            rs = ps.executeQuery();

            if (rs.next()) {

                int flag = rs.getInt("flag");
                String arrangementnumber = rs.getString("arrangementnumber");
                String workinghours = rs.getString("workinghours");
                String status = rs.getString("status");
                String workperformancedate = toDateString(rs.getDate("workperformancedate"));
                String workmannumber = rs.getString("workmannumber");
                String approver = rs.getString("approver");
                String wastesorting = rs.getString("wastesorting");

                baseworkinfo = new BaseWorkGInfo(
                        id, flag, arrangementnumber, workinghours, status,
                        workperformancedate, workmannumber, approver, wastesorting
                );
                // 一覧・更新・CSV取得のいずれでも、保存されたグループ区分を復元する。
                baseworkinfo.setWorkGroup(readWorkGroup(rs));

                // 明細情報は呼び出し元が必要なタイミングでFinishingInfoDAOから取得する。
                // 更新POSTでは承認者確認に親情報だけ使うため、ここで明細を読むと余分なDB接続待ちが発生する。
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } catch (NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return baseworkinfo;
    }

    // 仕上げ日報の親情報を更新する。子テーブルはServlet側で削除後に再登録する。
    public boolean updateOne(BaseWorkGInfo baseworkinfo) {

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "UPDATE baseworkinfo SET " +
                    "flag=?,arrangementnumber=?,workinghours=?,status=?,workperformancedate=?,workmannumber=?,approver=?,wastesorting=?,workgroup=? " +
                    "WHERE id=?"
            );

            ps.setInt(1, baseworkinfo.getFlag());
            ps.setString(2, baseworkinfo.getArrangementnumber());
            ps.setString(3, baseworkinfo.getWorkinghours());
            ps.setString(4, baseworkinfo.getStatus());
            setDateStringOrNull(ps, 5, baseworkinfo.getWorkperformancedate());
            ps.setString(6, baseworkinfo.getWorkmannumber());
            ps.setString(7, baseworkinfo.getApprover());
            ps.setString(8, baseworkinfo.getWastesorting());
            ps.setString(9, baseworkinfo.getWorkGroup());
            ps.setInt(10, baseworkinfo.getId());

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

    // 一覧画面のキーワード検索。状態、日付、担当者、承認者、廃棄物分別、品番、品名などを横断検索する。
    public List<BaseWorkGInfo> searchOne(String search) {

        List<BaseWorkGInfo> baseworkinfoList = new ArrayList<>();

        try {
            this.getConnection();

            ps = db.prepareStatement(
                    "SELECT DISTINCT b.* FROM baseworkinfo b " +
                    "LEFT JOIN finishinginfo f ON b.id = f.baseworkinfo_id " +
                    "WHERE " + NOT_EMPTY_LIST_ROW_CONDITION_WITH_ALIAS + " " +
                    "AND (" +
                    "b.status LIKE ? OR " +
                    "b.arrangementnumber LIKE ? OR " +
                    "b.workinghours LIKE ? OR " +
                    "DATE_FORMAT(b.workperformancedate, '%Y/%m/%d') LIKE ? OR " +
                    "b.workmannumber LIKE ? OR " +
                    "b.approver LIKE ? OR " +
                    "b.wastesorting LIKE ? OR " +
                    "f.columnlabel LIKE ? OR " +
                    "f.workdetails LIKE ? OR " +
                    "f.partnumber LIKE ? OR " +
                    "f.productname LIKE ? OR " +
                    "DATE_FORMAT(f.moldingdate, '%Y/%m/%d') LIKE ? " +
                    ") " +
                    "ORDER BY b.id DESC"
            );

            String pattern = "%" + search + "%";

            for (int i = 1; i <= 12; i++) {
                ps.setString(i, pattern);
            }

            rs = ps.executeQuery();

            while (rs.next()) {

                int id = rs.getInt("id");
                int flag = rs.getInt("flag");
                String arrangementnumber = rs.getString("arrangementnumber");
                String workinghours = rs.getString("workinghours");
                String status = rs.getString("status");
                String workperformancedate = toDateString(rs.getDate("workperformancedate"));
                String workmannumber = rs.getString("workmannumber");
                String approver = rs.getString("approver");
                String wastesorting = rs.getString("wastesorting");

                BaseWorkGInfo baseworkinfo = new BaseWorkGInfo(
                        id, flag, arrangementnumber, workinghours, status,
                        workperformancedate, workmannumber, approver, wastesorting
                );
                // 一覧・更新・CSV取得のいずれでも、保存されたグループ区分を復元する。
                baseworkinfo.setWorkGroup(readWorkGroup(rs));

                // A～Fの仕上げ明細を親情報へ保持する。
                baseworkinfo.setFinishingInfoList(new FinishingInfoDAO().findAll(id));

                baseworkinfoList.add(baseworkinfo);
            }

        } catch (SQLException | NamingException e) {
            e.printStackTrace();
        } finally {
            this.disconnect();
        }

        return baseworkinfoList;
    }

    // 仕上げ日報1件をCSV出力する。状態が承認以外の場合は出力せず、呼び出し元へ失敗を返す。
    public boolean downloadOne(int id) throws IOException {
        BaseWorkGInfo baseworkinfo = findOne(id);

        if (baseworkinfo == null) {
            System.out.println("DEBUG  : CSV出力対象の仕上げ日報が見つかりません。id=" + id);
            return false;
        }

        if (!isCsvOutputAllowed(baseworkinfo)) {
            System.out.println("DEBUG  : CSV出力対象外の状態です。id=" + id + ", status=" + baseworkinfo.getStatus());
            return false;
        }

        writeBaseWorkCsv(baseworkinfo);
        return true;
    }

    // 選択された日報を1件ずつ別CSVで出力する。CSV名はFI_作業日_手配番号_日勤夜勤区分。
    public void downloadSelected(String[] selectedIds) throws IOException {
        if (selectedIds != null) {
            for (String idStr : selectedIds) {
                try {
                    BaseWorkGInfo baseworkinfo = findOne(Integer.parseInt(idStr));
                    if (baseworkinfo != null && isCsvOutputAllowed(baseworkinfo)) {
                        writeBaseWorkCsv(baseworkinfo);
                    }
                } catch (NumberFormatException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    // 親情報を共通列として付与し、仕上げ明細A～Fを同じCSV内で行分けして書き出す。
    private void writeBaseWorkCsv(BaseWorkGInfo baseworkinfo) throws IOException {
        // dailyMoldingWorkのCSV名に寄せ、作業日・手配番号・日勤夜勤区分で識別しやすい名前にする。
        String fileName = "FI_"
                + toShortDateFileNamePart(baseworkinfo.getWorkperformancedate())
                + "_"
                + toFileNamePart(baseworkinfo.getArrangementnumber())
                + "_"
                + toWorkingHoursFileNamePart(baseworkinfo.getWorkinghours())
                + ".csv";

        String filePath = buildDownloadFilePath(fileName);

        // A～Fの列名で子テーブルを引けるようMap化し、同一CSVへA～Fの順に出力する。
        Map<String, FinishingInfo> finishingMap = toFinishingMap(new FinishingInfoDAO().findAll(baseworkinfo.getId()));

        //<!-- UM425QA-KIR915W -->
        //<!-- DESKTOP-KBUH9GC -->
        //<!-- String filePath = "."+ fileName; -->

        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- Raspberry Pi(127.0.0.1 ) -->
        //<!-- String filePath = "/var/samba/Data_Transfer/DailyFinishingWork_tomcat/Download_Files/"+ fileName; -->

        try (PrintWriter csvWriter = openUniqueCsvWriter(Path.of(filePath))) {
            writeCsvRow(csvWriter, createBaseWorkCsvHeader());

            boolean wroteDataRow = false;
            FinishingInfo firstNonDefectInfo = null;

            for (String label : new String[] {"A", "B", "C", "D", "E", "F"}) {
                FinishingInfo finishingInfo = finishingMap.get(label);

                // 不良分類コードが未入力の明細は、共通列も含めてCSVへ出力しない。
                if (hasDownloadDefectCode(finishingInfo)) {
                    writeCsvRow(csvWriter, createBaseWorkCsvRow(baseworkinfo, finishingInfo));
                    wroteDataRow = true;
                } else if (firstNonDefectInfo == null && hasDownloadNonDefectData(finishingInfo)) {
                    // 不良がない日報でも良品数・作業工数などの連携データを最低1行は残す。
                    firstNonDefectInfo = finishingInfo;
                }
            }

            if (!wroteDataRow) {
                writeCsvRow(csvWriter, createBaseWorkCsvRow(baseworkinfo, firstNonDefectInfo));
            }
            // PrintWriterが内部に保持した書込エラーも、一覧側の既存エラー表示へ伝える。
            if (csvWriter.checkError()) {
                throw new IOException("CSVファイルへの書き込みに失敗しました。");
            }
        }
    }

    // CSV出力先フォルダを確認し、存在しない場合は作成してからファイルパスを返す。
    private String buildDownloadFilePath(String fileName) throws IOException {
        Path downloadDirectory = Path.of(DOWNLOAD_DIRECTORY);
        // 複数リクエストが同時にフォルダを作成しても、既に存在するフォルダはそのまま使用する。
        Files.createDirectories(downloadDirectory);
        return downloadDirectory.resolve(fileName).toAbsolutePath().toString();
    }

    // 元のCSV名を優先し、重複時だけ拡張子の前に_1、_2の順で連番を付ける。
    // 存在確認と作成を別々に行うと同時出力で競合するため、CREATE_NEWで排他的に新規作成する。
    // 既存ファイルとの衝突だけを再試行し、権限不足などのエラーは呼び出し元へ返す。
    private static PrintWriter openUniqueCsvWriter(Path originalPath) throws IOException {
        String fileName = originalPath.getFileName().toString();
        String baseName = fileName.substring(0, fileName.length() - ".csv".length());
        for (long suffix = 0; ; suffix++) {
            Path candidate = suffix == 0 ? originalPath
                    : originalPath.resolveSibling(baseName + "_" + suffix + ".csv");
            try {
                return new PrintWriter(Files.newBufferedWriter(candidate, Charset.forName("Shift-JIS"),
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE));
            } catch (FileAlreadyExistsException e) {
                // 他リクエストが先に同名を確保した場合も、次の連番で新規作成し直す。
            }
        }
    }

    // CSVヘッダーを作成する。共通列の後ろに、A～F各行で共通の明細列を並べる。
    private List<String> createBaseWorkCsvHeader() {
        List<String> header = new ArrayList<>();

        header.add("フラグ");
        header.add("手配番号");
        header.add("作業実績日");
        header.add("作業担当者");
        header.add("日勤夜勤区分");

        header.add("良品数");
        header.add("合計不良数");
        header.add("作業工数");
        header.add("機械時間");
        header.add("機械コード");
        header.add("品番");
        header.add("品名");
        header.add("備考");

        header.add("不良分類コード1");
        header.add("不良数1");
        header.add("不良分類コード2");
        header.add("不良数2");
        header.add("不良分類コード3");
        header.add("不良数3");
        header.add("不良分類コード4");
        header.add("不良数4");
        header.add("不良分類コード5");
        header.add("不良数5");
        header.add("不良分類コード6");
        header.add("不良数6");
        header.add("不良分類コード7");
        header.add("不良数7");
        header.add("不良分類コード8");
        header.add("不良数8");
        header.add("不良分類コード9");
        header.add("不良数9");
        header.add("予備品番1");
        header.add("予備品番2");
        header.add("予備品番3");
        header.add("予備不良数1");
        header.add("予備不良数2");
        header.add("予備不良数3");

        return header;
    }

    // 仕上げ日報1件分のCSV行を作成する。作業担当者は名前ではなくPINへ変換して出力する。
    private List<String> createBaseWorkCsvRow(BaseWorkGInfo baseworkinfo, FinishingInfo finishingInfo) {
        List<String> row = new ArrayList<>();

        row.add(value(baseworkinfo.getFlag()));
        row.add(value(baseworkinfo.getArrangementnumber()));
        row.add(value(baseworkinfo.getWorkperformancedate()));
        row.add(value(toWorkerPin(baseworkinfo.getWorkmannumber())));
        row.add(value(baseworkinfo.getWorkinghours()));
        addFinishingColumns(row, finishingInfo);

        return row;
    }

    // 仕上げ明細をA～Fのcolumnlabelで参照できるMapへ変換する。
    private Map<String, FinishingInfo> toFinishingMap(List<FinishingInfo> list) {
        Map<String, FinishingInfo> map = new HashMap<>();

        if (list == null) {
            return map;
        }

        for (FinishingInfo info : list) {
            map.put(info.getColumnlabel(), info);
        }

        return map;
    }

    // 仕上げ明細のA～F列セットをCSV行へ追加する。数量系はdailyMoldingWorkの良品数/不良数/工数の並びに寄せる。
    private void addFinishingColumns(List<String> row, FinishingInfo info) {
        row.add(value(info == null ? null : info.getGoodquantity()));
        row.add(value(info == null ? null : info.getTotalnumberdefects()));
        row.add(value(info == null ? null : info.getWorktime()));
        // 機械時間・機械コードは仕上げ日報側に対応項目がないため空欄で出力する。
        row.add("");
        row.add("");
        // dailyMoldingWorkの機械時間・機械コード相当位置は、仕上げ日報では品番・品名として出力する。
        row.add(value(info == null ? null : info.getPartnumber()));
        row.add(value(info == null ? null : info.getProductname()));
        // 備考は仕上げ日報側に対応項目がないため空欄で出力する。
        row.add("");

        addDefectColumns(row, info == null ? null : info.getDefectclassificationcode1(), info == null ? 0 : info.getNumberdefects1());
        addDefectColumns(row, info == null ? null : info.getDefectclassificationcode2(), info == null ? 0 : info.getNumberdefects2());
        addDefectColumns(row, info == null ? null : info.getDefectclassificationcode3(), info == null ? 0 : info.getNumberdefects3());
        addDefectColumns(row, info == null ? null : info.getDefectclassificationcode4(), info == null ? 0 : info.getNumberdefects4());
        addDefectColumns(row, info == null ? null : info.getDefectclassificationcode5(), info == null ? 0 : info.getNumberdefects5());
        addDefectColumns(row, info == null ? null : info.getDefectclassificationcode6(), info == null ? 0 : info.getNumberdefects6());
        addBlankDownloadColumns(row, 12);
    }

    // 仕上げ日報では不良7～9・予備品番・予備不良数を持たないため、連携用の空欄列として追加する。
    private void addBlankDownloadColumns(List<String> row, int count) {
        for (int i = 0; i < count; i++) {
            row.add("");
        }
    }

    // 不良分類コードが未入力の場合は、対応する不良数も空欄にして不要な0出力を防ぐ。
    private void addDefectColumns(List<String> row, String defectCode, int numberDefects) {
        String downloadCode = toDownloadDefectCode(defectCode);

        if (downloadCode.equals("")) {
            row.add("");
            row.add("");
            return;
        }

        row.add(downloadCode);
        row.add(value(numberDefects));
    }

    // A～F明細にCSV出力対象の不良分類コードが1つでもあるか確認する。
    private boolean hasDownloadDefectCode(FinishingInfo info) {
        if (info == null) {
            return false;
        }

        return !toDownloadDefectCode(info.getDefectclassificationcode1()).equals("")
                || !toDownloadDefectCode(info.getDefectclassificationcode2()).equals("")
                || !toDownloadDefectCode(info.getDefectclassificationcode3()).equals("")
                || !toDownloadDefectCode(info.getDefectclassificationcode4()).equals("")
                || !toDownloadDefectCode(info.getDefectclassificationcode5()).equals("")
                || !toDownloadDefectCode(info.getDefectclassificationcode6()).equals("");
    }

    // 不良コードがない日報でも、良品数や作業工数など出力すべき明細データがあるか確認する。
    private boolean hasDownloadNonDefectData(FinishingInfo info) {
        if (info == null) {
            return false;
        }

        return info.getGoodquantity() != 0
                || info.getTotalnumberdefects() != 0
                || info.getWorktime() != 0;
    }

    // 作業担当者名からPINを取得する。CSV連携では名前ではなくPINを作業者コードとして扱う。
    private String toWorkerPin(String workerName) {
        if (workerName == null || workerName.trim().equals("")) {
            return "";
        }

        return new UserDAO().findPinByName(workerName);
    }

    // CSV 1行分を書き込む。各値のエスケープはtoCsvValueへ集約する。
    private void writeCsvRow(PrintWriter csvWriter, List<String> columns) {
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                csvWriter.print(",");
            }
            csvWriter.print(toCsvValue(columns.get(i)));
        }
        csvWriter.println();
    }

    // CSV列へ出力する値を文字列化する。nullは空欄として扱い、不要な"null"出力を防ぐ。
    private String value(Object value) {
        if (value == null) {
            return "";
        }

        return String.valueOf(value);
    }

    // CSV出力可能条件。承認済み以外の一時保存/未承認日報は出力しない。
    private boolean isCsvOutputAllowed(BaseWorkGInfo baseworkinfo) {
        return baseworkinfo != null && "承認".equals(baseworkinfo.getStatus());
    }

    // ファイル名に使えない記号を置換する。IDなどに安全に使う。
    private String toFileNamePart(String value) {
        if (value == null || value.trim().equals("")) {
            return "";
        }

        return value.trim().replaceAll("[\\\\/:*?\"<>|]", "-");
    }

    // 日付文字列から数字だけを抜き出す。yyyy/MM/dd → yyyyMMddにするため。
    private String toDateFileNamePart(String value) {
        if (value == null || value.trim().equals("")) {
            return "";
        }

        return value.trim().replaceAll("[^0-9]", "");
    }

    // dailyMoldingWorkのCSV名に合わせ、作業日をyyMMdd形式へ変換する。
    private String toShortDateFileNamePart(String value) {
        String datePart = toDateFileNamePart(value);

        if (datePart.length() >= 8) {
            return datePart.substring(2, 8);
        }

        return datePart;
    }

    // dailyMoldingWorkと同じく、CSVファイル名の日勤夜勤区分は英字表記へ変換する。
    private String toWorkingHoursFileNamePart(String workinghours) {
        if ("日勤".equals(workinghours)) {
            return "Dayshift";
        }

        if ("夜勤".equals(workinghours)) {
            return "Nightshift";
        }

        return toFileNamePart(workinghours);
    }

    // CSV出力用に不良分類コードを数字だけへ整形する。名称付きコードを連携先へ渡さないための変換。
    private String toDownloadDefectCode(String value) {
        if (value == null) {
            return "";
        }

        // 画面選択肢が「1010:強制廃棄」のような表記でも、先頭のコード部分だけを対象にする。
        String code = value.replace('：', ':').trim();
        int separatorIndex = code.indexOf(':');
        if (separatorIndex >= 0) {
            code = code.substring(0, separatorIndex);
        }

        // CSV連携ではコード値として扱うため、名称・空白・記号を除去して数字だけに統一する。
        return code.replaceAll("[^0-9]", "");
    }

    // CSV値の基本エスケープ。nullは空文字として扱う。
    private String toCsvValue(String value) {
        if (value == null) {
            return "";
        }

        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    // 仕上げ日報の親テーブルを1件削除する。子テーブルは外部キーON DELETE CASCADEで削除される想定。
    public boolean deleteOne(int id) {

        try {
            this.getConnection();

            ps = db.prepareStatement("DELETE FROM baseworkinfo WHERE id=?");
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
}
