-- タスク管理ボード: 動作確認用のテストデータ
-- 実行は手動で行う(自動実行はしない)。
-- cards テーブルが空の場合だけ投入する。1件でもデータがあれば、何も追加しない。
-- 期限は、実行した日(データベースの日付)を基準に決める。

INSERT INTO cards (title, list_id, due_date, position)
SELECT title, list_id, due_date, position
FROM (
    VALUES
        ('サンプル: 要件定義を作る', 'done',  CURRENT_DATE - 14, 0),
        ('サンプル: 買い物に行く',   'todo',  NULL,              1),
        ('サンプル: 参考書を読む',   'doing', NULL,              1),
        ('サンプル: レポートを書く', 'todo',  CURRENT_DATE + 7,  0),
        ('サンプル: 課題を進める',   'doing', CURRENT_DATE - 7,  0)
) AS sample (title, list_id, due_date, position)
WHERE NOT EXISTS (SELECT 1 FROM cards)
RETURNING id, title, created_at;
