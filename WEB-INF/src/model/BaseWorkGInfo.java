package model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/*
 * 仕上げ日報の親情報を表すモデル。
 * 作業日、作業者、承認者など、日報全体で共通する情報を保持する。
 */
public class BaseWorkGInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String GROUP_RUBBER = "rubber";
    public static final String GROUP_RESIN = "resin";
    // baseworkinfo.workgroup：保存後も入力仕様を復元する区分。既存日報はゴムGとして扱う。
    private String workGroup = GROUP_RUBBER;

    /** 日報のグループ区分を返す。旧形式のモデルではゴムGを既定値とする。 */
    public String getWorkGroup() {
        return workGroup == null ? GROUP_RUBBER : workGroup;
    }

    /** 検証済みのグループ区分を設定する。DBにもこの値を保存する。 */
    public void setWorkGroup(String workGroup) {
        this.workGroup = workGroup;
    }

    /** 樹脂Gの任意項目・非表示項目を判定する。 */
    public boolean isResinGroup() {
        return GROUP_RESIN.equals(getWorkGroup());
    }

    private int id;                         // ID
    private int flag;                       // フラグ
    private String arrangementnumber;       // 手配番号
    private String workinghours;            // 日勤夜勤区分
    private String status;                  // 状態
    private String workperformancedate;     // 作業実績日
    private String workmannumber;           // 作業担当者
    private String approver;                // 承認者
    private String wastesorting;            // 廃棄物分別

    /*
     * A/B/C/D/E/F の仕上げ明細一覧。
     * 親1件に対して、子明細を最大6件保持する。
     */
    private List<FinishingInfo> finishingInfoList = new ArrayList<>();

    public BaseWorkGInfo() {
    }

    public BaseWorkGInfo(
            int flag, String arrangementnumber, String workinghours, String status,
            String workperformancedate, String workmannumber, String approver, String wastesorting
    ) {
        this.flag = flag;
        this.arrangementnumber = arrangementnumber;
        this.workinghours = workinghours;
        this.status = status;
        this.workperformancedate = workperformancedate;
        this.workmannumber = workmannumber;
        this.approver = approver;
        this.wastesorting = wastesorting;
    }

    public BaseWorkGInfo(
            int id, int flag, String arrangementnumber, String workinghours, String status,
            String workperformancedate, String workmannumber, String approver, String wastesorting
    ) {
        this(flag, arrangementnumber, workinghours, status, workperformancedate, workmannumber, approver, wastesorting);
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }


    public int getFlag() {
        return flag;
    }

    public void setFlag(int flag) {
        this.flag = flag;
    }


    public String getArrangementnumber() {
        return arrangementnumber;
    }

    public void setArrangementnumber(String arrangementnumber) {
        this.arrangementnumber = arrangementnumber;
    }


    public String getWorkinghours() {
        return workinghours;
    }

    public void setWorkinghours(String workinghours) {
        this.workinghours = workinghours;
    }


    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }


    public String getWorkperformancedate() {
        return workperformancedate;
    }

    public void setWorkperformancedate(String workperformancedate) {
        this.workperformancedate = workperformancedate;
    }


    public String getWorkmannumber() {
        return workmannumber;
    }

    public void setWorkmannumber(String workmannumber) {
        this.workmannumber = workmannumber;
    }


    public String getApprover() {
        return approver;
    }

    public void setApprover(String approver) {
        this.approver = approver;
    }


    public String getWastesorting() {
        return wastesorting;
    }

    public void setWastesorting(String wastesorting) {
        this.wastesorting = wastesorting;
    }


    public List<FinishingInfo> getFinishingInfoList() {
        return finishingInfoList;
    }

    public void setFinishingInfoList(List<FinishingInfo> finishingInfoList) {
        this.finishingInfoList = finishingInfoList;
    }
}
