-- 処理概要：日報の樹脂G／ゴムG区分を保存し、再編集時も入力仕様を復元する。
-- 注意点：アプリ更新前に対象DBで1回実行する。既存日報は従来仕様のゴムGとする。
-- 手配番号・成形作業者の空欄から区分を推測すると、一時保存データを誤判定するため専用列を使用する。
ALTER TABLE baseworkinfo
    ADD COLUMN workgroup VARCHAR(10) NOT NULL DEFAULT 'rubber';
