package model;

import java.io.Serializable;

/*
 * 製品情報の1行分を表すモデル。
 * 品番・品名を保持する。
 */
public class BaseWorkInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;                         // ID
    private String partnumber;              // 品番
    private String productname;             // 品名

    public BaseWorkInfo() {
    }

    /*
     * ==================================================
     * INSERT用コンストラクタ
     * ==================================================
     */
    public BaseWorkInfo(
            String partnumber, String productname
    ) {
        this.partnumber = partnumber;
        this.productname = productname;
    }

    /*
     * ==================================================
     * SELECT / UPDATE用コンストラクタ
     * ==================================================
     */
    public BaseWorkInfo(
            int id, String partnumber, String productname
    ) {
        this(partnumber, productname);
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public String getPartnumber() {
        return partnumber;
    }

    public String getProductname() {
        return productname;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setPartnumber(String partnumber) {
        this.partnumber = partnumber;
    }

    public void setProductname(String productname) {
        this.productname = productname;
    }
}