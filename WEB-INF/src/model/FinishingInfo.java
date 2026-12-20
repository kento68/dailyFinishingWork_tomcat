package model;

import java.io.Serializable;

/*
 * 仕上げ日報の仕上げ明細情報を表すモデル。
 * A/B/C/D/E/Fごとの作業内容、品番、数量、不良情報、作業時間を保持する。
 */
public class FinishingInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;                         // ID
    private int baseworkinfoId;             // 親テーブル baseworkinfo のID

    private String columnlabel;             // A/B/C/D/E/F
    private String workdetails;             // 作業内容
    private String worker;                  // 作業者
    private String partnumber;              // 品番
    private String productname;             // 品名
    private String moldingdate;             // 成形日

    private int goodquantity;               // 良品数
    private int totalnumberdefects;         // 合計不良数

    private String defectclassificationcode1; // 不良分類コード1
    private int numberdefects1;               // 不良数1

    private String defectclassificationcode2; // 不良分類コード2
    private int numberdefects2;               // 不良数2

    private String defectclassificationcode3; // 不良分類コード3
    private int numberdefects3;               // 不良数3

    private String defectclassificationcode4; // 不良分類コード4
    private int numberdefects4;               // 不良数4

    private String defectclassificationcode5; // 不良分類コード5
    private int numberdefects5;               // 不良数5

    private String defectclassificationcode6; // 不良分類コード6
    private int numberdefects6;               // 不良数6

    private int total;                      // 仕上げ数
    private float worktime;                 // 作業時間

    public FinishingInfo() {
    }

    public FinishingInfo(
            int baseworkinfoId, String columnlabel, String workdetails,
            String worker, String partnumber, String productname, String moldingdate,
            int goodquantity, int totalnumberdefects,
            String defectclassificationcode1, int numberdefects1,
            String defectclassificationcode2, int numberdefects2,
            String defectclassificationcode3, int numberdefects3,
            String defectclassificationcode4, int numberdefects4,
            String defectclassificationcode5, int numberdefects5,
            String defectclassificationcode6, int numberdefects6,
            int total, float worktime
    ) {
        this.baseworkinfoId = baseworkinfoId;
        this.columnlabel = columnlabel;
        this.workdetails = workdetails;
        this.worker = worker;
        this.partnumber = partnumber;
        this.productname = productname;
        this.moldingdate = moldingdate;

        this.goodquantity = goodquantity;
        this.totalnumberdefects = totalnumberdefects;

        this.defectclassificationcode1 = defectclassificationcode1;
        this.numberdefects1 = numberdefects1;
        this.defectclassificationcode2 = defectclassificationcode2;
        this.numberdefects2 = numberdefects2;
        this.defectclassificationcode3 = defectclassificationcode3;
        this.numberdefects3 = numberdefects3;
        this.defectclassificationcode4 = defectclassificationcode4;
        this.numberdefects4 = numberdefects4;
        this.defectclassificationcode5 = defectclassificationcode5;
        this.numberdefects5 = numberdefects5;
        this.defectclassificationcode6 = defectclassificationcode6;
        this.numberdefects6 = numberdefects6;

        this.total = total;
        this.worktime = worktime;
    }

    public FinishingInfo(
            int id, int baseworkinfoId, String columnlabel, String workdetails,
            String worker, String partnumber, String productname, String moldingdate,
            int goodquantity, int totalnumberdefects,
            String defectclassificationcode1, int numberdefects1,
            String defectclassificationcode2, int numberdefects2,
            String defectclassificationcode3, int numberdefects3,
            String defectclassificationcode4, int numberdefects4,
            String defectclassificationcode5, int numberdefects5,
            String defectclassificationcode6, int numberdefects6,
            int total, float worktime
    ) {
        this(
                baseworkinfoId, columnlabel, workdetails,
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

        this.id = id;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }


    public int getBaseworkinfoId() {
        return baseworkinfoId;
    }

    public void setBaseworkinfoId(int baseworkinfoId) {
        this.baseworkinfoId = baseworkinfoId;
    }


    public String getColumnlabel() {
        return columnlabel;
    }

    public void setColumnlabel(String columnlabel) {
        this.columnlabel = columnlabel;
    }


    public String getWorkdetails() {
        return workdetails;
    }

    public void setWorkdetails(String workdetails) {
        this.workdetails = workdetails;
    }

    public String getWorker() {
        return worker;
    }

    public void setWorker(String worker) {
        this.worker = worker;
    }


    public String getPartnumber() {
        return partnumber;
    }

    public void setPartnumber(String partnumber) {
        this.partnumber = partnumber;
    }


    public String getProductname() {
        return productname;
    }

    public void setProductname(String productname) {
        this.productname = productname;
    }


    public String getMoldingdate() {
        return moldingdate;
    }

    public void setMoldingdate(String moldingdate) {
        this.moldingdate = moldingdate;
    }


    public int getGoodquantity() {
        return goodquantity;
    }

    public void setGoodquantity(int goodquantity) {
        this.goodquantity = goodquantity;
    }


    public int getTotalnumberdefects() {
        return totalnumberdefects;
    }

    public void setTotalnumberdefects(int totalnumberdefects) {
        this.totalnumberdefects = totalnumberdefects;
    }


    public String getDefectclassificationcode1() {
        return defectclassificationcode1;
    }

    public void setDefectclassificationcode1(String defectclassificationcode1) {
        this.defectclassificationcode1 = defectclassificationcode1;
    }

    public int getNumberdefects1() {
        return numberdefects1;
    }

    public void setNumberdefects1(int numberdefects1) {
        this.numberdefects1 = numberdefects1;
    }


    public String getDefectclassificationcode2() {
        return defectclassificationcode2;
    }

    public void setDefectclassificationcode2(String defectclassificationcode2) {
        this.defectclassificationcode2 = defectclassificationcode2;
    }

    public int getNumberdefects2() {
        return numberdefects2;
    }

    public void setNumberdefects2(int numberdefects2) {
        this.numberdefects2 = numberdefects2;
    }


    public String getDefectclassificationcode3() {
        return defectclassificationcode3;
    }

    public void setDefectclassificationcode3(String defectclassificationcode3) {
        this.defectclassificationcode3 = defectclassificationcode3;
    }

    public int getNumberdefects3() {
        return numberdefects3;
    }

    public void setNumberdefects3(int numberdefects3) {
        this.numberdefects3 = numberdefects3;
    }


    public String getDefectclassificationcode4() {
        return defectclassificationcode4;
    }

    public void setDefectclassificationcode4(String defectclassificationcode4) {
        this.defectclassificationcode4 = defectclassificationcode4;
    }

    public int getNumberdefects4() {
        return numberdefects4;
    }

    public void setNumberdefects4(int numberdefects4) {
        this.numberdefects4 = numberdefects4;
    }


    public String getDefectclassificationcode5() {
        return defectclassificationcode5;
    }

    public void setDefectclassificationcode5(String defectclassificationcode5) {
        this.defectclassificationcode5 = defectclassificationcode5;
    }

    public int getNumberdefects5() {
        return numberdefects5;
    }

    public void setNumberdefects5(int numberdefects5) {
        this.numberdefects5 = numberdefects5;
    }


    public String getDefectclassificationcode6() {
        return defectclassificationcode6;
    }

    public void setDefectclassificationcode6(String defectclassificationcode6) {
        this.defectclassificationcode6 = defectclassificationcode6;
    }

    public int getNumberdefects6() {
        return numberdefects6;
    }

    public void setNumberdefects6(int numberdefects6) {
        this.numberdefects6 = numberdefects6;
    }


    public int getTotal() {
        return total;
    }

    public void setTotal(int total) {
        this.total = total;
    }


    public float getWorktime() {
        return worktime;
    }

    public void setWorktime(float worktime) {
        this.worktime = worktime;
    }
}
