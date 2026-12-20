# 日報管理システム プログラム構成・フローチャート

## 1. システム全体構成

```mermaid
flowchart LR
    U[利用者] --> J[JSP 画面]
    J -->|GET / POST| S[Servlet]
    S -->|入力値・検索条件| M[Model]
    S -->|検索・登録・更新・削除| D[DAO]
    D -->|PreparedStatement| DB[(MySQL)]
    DB --> D
    D -->|Model / List| S
    S -->|request attribute| J
    S -->|PRG: redirect| L[一覧 Servlet]
```

Tomcat9 を前提とし、Servlet API はすべて `javax.servlet.*` を使用している。

## 2. 主要プログラム対応表

|機能|画面|Servlet|DAO|Model|主なDBテーブル|
|---|---|---|---|---|---|
|ログイン|`index.jsp`|`Login`|`UserDAO`|`User`, `LoginLogic`|`user_master.users`|
|ログアウト|`index.jsp`|`Logout`|-|`User`（session）|-|
|仕上げ日報一覧|`baseworklist.jsp`|`BaseWorkList`|`BaseWorkDAO`, `FinishingInfoDAO`|`BaseWorkInfo`, `FinishingInfo`|`baseworkinfo`, `finishinginfo`|
|仕上げ日報登録・編集|`baseworkform.jsp`|`BaseWorkForm`|`BaseWorkDAO`, `FinishingInfoDAO`, `ProductComponentDAO`, `UserDAO`|`BaseWorkInfo`, `FinishingInfo`|`baseworkinfo`, `finishinginfo`|
|品番・品名マスタ一覧|`productcomponentlist.jsp`|`ProductComponentList`|`ProductComponentDAO`|`ProductComponentInfo`|品番・品名マスタテーブル|
|品番・品名マスタ登録・編集|`productcomponentform.jsp`|`ProductComponentForm`|`ProductComponentDAO`|`ProductComponentInfo`|品番・品名マスタテーブル|
|ユーザーマスタ一覧|`userlist.jsp`|`UserList`|`UserDAO`|`UserInfo`|`user_master.users`|
|ユーザーマスタ登録・編集|`userform.jsp`|`UserForm`|`UserDAO`|`UserInfo`|`user_master.users`|
|入力値共通正規化|-|各Servletから利用|-|`FormValueNormalizer`|-|

## 3. ログイン処理

```mermaid
flowchart TD
    A[index.jspで氏名・暗証番号入力] --> B[POST /Login]
    B --> C[UTF-8設定]
    C --> D[前後空白・全角文字・連続空白を正規化]
    D --> E{未入力または不正文字か}
    E -->|はい| F[候補者一覧とエラーをrequestへ設定]
    F --> G[index.jspへforward]
    E -->|いいえ| H{共通ユーザーか}
    H -->|はい| I[作業者権限のUserをsessionへ保存]
    H -->|いいえ| J[LoginLogic.authenticate]
    J --> K[UserDAOでユーザー照合]
    K --> L{認証成功か}
    L -->|いいえ| F
    L -->|はい| M[認証済みUserをsessionへ保存]
    I --> N[BaseWorkListへredirect]
    M --> N
```

## 4. ログアウト処理

```mermaid
flowchart TD
    A[GET /Logout] --> B[sessionを取得]
    B --> C[sessionを破棄]
    C --> D[index.jspへforward]
```

## 5. 仕上げ日報一覧

```mermaid
flowchart TD
    A[GETまたはPOST /BaseWorkList] --> B{actionの種類}
    B -->|通常表示・検索| C[検索語・ページ・表示件数を正規化]
    C --> D{検索語が空か}
    D -->|はい| E[BaseWorkDAO.countAll / findPage]
    D -->|いいえ| F[BaseWorkDAO.countSearch / searchPage]
    E --> G[一覧・ページ情報をrequestへ設定]
    F --> G
    G --> H[baseworklist.jspへforward]
    B -->|download| I[idを数値変換]
    I --> J[BaseWorkDAO.downloadOne]
    J --> K[結果メッセージをsessionへ設定]
    K --> L[検索・ページ条件を保持してredirect]
    B -->|delete| M[idを数値変換]
    M --> N[BaseWorkDAO.deleteOne]
    N --> K
    B -->|選択行処理| O[選択IDごとに削除またはCSV出力]
    O --> K
```

## 6. 仕上げ日報の新規表示・編集表示

```mermaid
flowchart TD
    A[GET /BaseWorkForm] --> B{action}
    B -->|指定なし・insert| C[新規用BaseWorkInfoと空の明細一覧]
    B -->|update| D{idが有効か}
    D -->|いいえ| E[エラーをsessionへ設定]
    E --> F[BaseWorkListへredirect]
    D -->|はい| G[BaseWorkDAO.findOne]
    G --> H{親データが存在するか}
    H -->|いいえ| E
    H -->|はい| I[FinishingInfoDAO.findAll]
    I --> J[親・明細をrequestへ設定]
    C --> K[品番候補・ユーザー候補・ログインユーザーを設定]
    J --> K
    K --> L[baseworkform.jspへforward]
```

## 7. 仕上げ日報の登録・更新

```mermaid
flowchart TD
    A[baseworkform.jspからPOST] --> B{補助通信か}
    B -->|品番・品名候補取得| C[ProductComponentDAOで候補検索]
    C --> D[候補情報を画面へ返す]
    B -->|登録・更新| E[親項目と明細配列を取得]
    E --> F[文字列正規化・数値変換]
    F --> G{手配番号形式は正しいか}
    G -->|いいえ| X[入力内容とエラーを保持してformへforward]
    G -->|はい| H{本登録に必要な項目が揃うか}
    H -->|いいえ| X
    H -->|はい| I{承認者選択が権限ルールに適合するか}
    I -->|いいえ| X
    I -->|はい| J[BaseWorkInfoを生成]
    J --> K[明細行ごとにFinishingInfoを生成]
    K --> L{idが既存データを示すか}
    L -->|はい| M[BaseWorkDAO.updateOne]
    M --> N[既存明細をdeleteAll]
    N --> O[新しい明細をinsertAll]
    L -->|いいえ| P[BaseWorkDAO.insertOne]
    P --> Q[採番された親IDを明細へ設定]
    Q --> O
    O --> R[登録・更新結果をsessionへ設定]
    R --> S[BaseWorkListへredirect]
```

注意：親テーブル更新と明細の全削除・再登録は複数DAO呼び出しで構成されているため、途中失敗時の整合性確認が重要である。

## 8. 品番・品名マスタ一覧

```mermaid
flowchart TD
    A[GETまたはPOST /ProductComponentList] --> B{action}
    B -->|通常表示・検索| C[検索語・ページ条件を正規化]
    C --> D{検索語が空か}
    D -->|はい| E[countAll / findPage]
    D -->|いいえ| F[countSearch / searchPage]
    E --> G[productcomponentlist.jspへforward]
    F --> G
    B -->|insert| H[空の登録画面へforward]
    B -->|delete| I[単一または選択グループを削除]
    B -->|download| J[単一または選択グループをCSV出力]
    I --> K[結果を設定して一覧へredirect]
    J --> K
```

## 9. 品番・品名マスタ登録・編集

```mermaid
flowchart TD
    A[GET /ProductComponentForm] --> B{update指定か}
    B -->|いいえ| C[空の登録画面を表示]
    B -->|はい| D{idが有効か}
    D -->|いいえ| E[一覧へエラー付きredirect]
    D -->|はい| F[ProductComponentDAO.findOne]
    F --> G[編集対象をrequestへ設定]
    G --> H[productcomponentform.jspへforward]
    C --> H
    I[POST /ProductComponentForm] --> J[品番・品名を取得・正規化]
    J --> K{入力チェック成功か}
    K -->|いいえ| L[入力内容とエラーを保持してformへforward]
    K -->|はい| M{idが既存データを示すか}
    M -->|はい| N[ProductComponentDAO.updateOne]
    M -->|いいえ| O[ProductComponentDAO.insertOne]
    N --> P[ProductComponentListへredirect]
    O --> P
```

## 10. ユーザーマスタ一覧

```mermaid
flowchart TD
    A[GETまたはPOST /UserList] --> B{action}
    B -->|通常表示・検索| C[UserDAO.findAllまたはsearchOne]
    C --> D[一覧をrequestへ設定]
    D --> E[userlist.jspへforward]
    B -->|insert| F[空のuserform.jspへforward]
    B -->|delete| G[単一または選択ユーザーを削除]
    B -->|download| H[単一または選択ユーザーをCSV出力]
    G --> I[結果メッセージを設定]
    H --> I
    I --> E
```

## 11. ユーザーマスタ登録・編集

```mermaid
flowchart TD
    A[GET /UserForm] --> B{update指定か}
    B -->|いいえ| C[空の登録画面を表示]
    B -->|はい| D{idが有効か}
    D -->|いいえ| E[UserListへredirect]
    D -->|はい| F[UserDAO.findOne]
    F --> G[userform.jspへforward]
    C --> G
    H[POST /UserForm] --> I[各入力値を正規化]
    I --> J[氏名・ユーザーID・暗証番号・必須項目を検証]
    J --> K{入力エラーがあるか}
    K -->|はい| L[入力内容とエラーを保持してformへforward]
    K -->|いいえ| M{氏名またはユーザーIDが重複するか}
    M -->|はい| L
    M -->|いいえ| N{idが既存データを示すか}
    N -->|はい| O[UserDAO.updateOne]
    N -->|いいえ| P[UserDAO.insertOne]
    O --> Q[UserListを再取得して一覧へforward]
    P --> Q
```

## 12. 入力値正規化の共通フロー

```mermaid
flowchart LR
    A[form parameter] --> B{nullか}
    B -->|はい| C[空文字]
    B -->|いいえ| D[全角英数字・記号を半角へ変換]
    D --> E[全角スペースを半角へ変換]
    E --> F[前後空白を除去]
    F --> G[連続空白を1つへ整理]
    G --> H[項目別の必須・形式・不正文字チェック]
    H --> I{妥当か}
    I -->|いいえ| J[DB処理を止めて画面へエラー返却]
    I -->|はい| K[Modelへ設定]
    K --> L[PreparedStatementでDAOへ渡す]
```

## 13. 親子データの関係

```mermaid
erDiagram
    BASEWORKINFO ||--o{ FINISHINGINFO : "id = baseworkinfo_id"
    BASEWORKINFO {
        int id PK
        int flag
        string arrangementnumber
        string workinghours
        string status
        date workperformancedate
        string workmannumber
        string approver
        string wastesorting
    }
    FINISHINGINFO {
        int id PK
        int baseworkinfo_id FK
        string columnlabel
        string workdetails
        string partnumber
        string productname
        date moldingdate
        int goodquantity
        int totalnumberdefects
        int total
        float worktime
    }
```

`BaseWorkInfo` が日報のヘッダー（親）、`FinishingInfo` が作業明細（子）を表す。日報削除時は、DB外部キーの `ON DELETE CASCADE` により明細も削除される想定になっている。

