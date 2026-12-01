# AIcourse
AIcourse projects
Git merge practice
GitHub CLI pull request practice

## ドキュメント

- [REQUIREMENTS.md](./REQUIREMENTS.md) — 要件定義書(プロジェクト概要・非機能要件・制約事項・将来拡張候補)
- [FUNCTIONAL_REQUIREMENTS.md](./FUNCTIONAL_REQUIREMENTS.md) — 機能要件・受け入れ基準・ユースケース
- [SCREEN_DESIGN.md](./SCREEN_DESIGN.md) — 画面設計
- [DATABASE_DESIGN.md](./DATABASE_DESIGN.md) — データ保存方式(localStorage)・データ構造、PostgreSQL のテーブル設計(現行アプリとは未連携)
- [TECH_STACK.md](./TECH_STACK.md) — 使用技術とその役割
- [API_DESIGN.md](./API_DESIGN.md) — カードの読み取り API の設計
- [db/schema.sql](./db/schema.sql) — PostgreSQL の `cards` テーブルを作成する SQL(手動で実行する)
- [db/seed.sql](./db/seed.sql) — 動作確認用のテストデータを投入する SQL(手動で実行する)

## 開発の運用ルール

開発は「Issue → ブランチ → Pull Request → `main` へマージ」の順に進める。`main` への直接の変更は行わない。

- [CLAUDE.md](./CLAUDE.md) — ブランチ・Issue・コミット・テストなどの開発ルール
- [Issue テンプレート](./.github/ISSUE_TEMPLATE/task.md) — Issue を作成するときの形式
- [Pull Request テンプレート](./.github/pull_request_template.md) — Pull Request を作成するときの形式

## 現在の状況(2026-12-01 の作業時点)

- 画面(`index.html`)は、引き続き **localStorage** にデータを保存する。PostgreSQL は使っていない。
- カードの**読み取り API**(一覧取得、1件取得)を実装した。自動テストは全12件が成功し、実際の通信でも取得できることを確認した(確認方法ごとの内訳は [API_DESIGN.md](./API_DESIGN.md) の「8.3 確認の状況」)。
- `cards` テーブルには、`db/seed.sql` で投入したサンプルデータ5件を、今後の学習と確認に活用するため残している(この時点の状態。今後の操作で変わる)。
- **登録・更新・削除の API は未実装。フロントエンドとバックエンドの連携も未実装。**

## バックエンド(PostgreSQL + Spring Boot)の開発手順

前提: Docker Desktop が起動していること。

```powershell
docker compose up -d --wait   # PostgreSQL 16 を起動(healthy まで待つ)
cd backend
.\gradlew.bat test            # すべての自動テスト(DB 接続テストと API のテスト)
.\gradlew.bat bootRun --args='--server.address=127.0.0.1'   # 起動(http://127.0.0.1:8080/actuator/health)
```

- **起動するときは `--args='--server.address=127.0.0.1'` を必ず指定する。** このパソコン内からの接続だけを受け付ける指定である。付けずに起動すると、接続元は限定されない。API にはログイン機能がない。
- **確認が終わったら、サーバーを停止する。** 起動したターミナルで `Ctrl+C` を押す(この停止操作は、2026-12-01 の作業では未確認)。
- **DB を先に起動すること。** `DatabaseConnectionTest` と `CardApiTest` は実際に PostgreSQL へ接続するため、DB が停止中だと失敗する。`cards` テーブルへのアクセス確認(`canAccessCardsTable`)と API のテストは、テーブルを作成してからでないと失敗する。
- 自動テストは、2026-12-01 に全12件が成功した。`CardApiTest` が追加した行は、テストの終了時に取り消される(自動採番の番号は進む)。
- **通常の停止は `docker compose stop`。** コンテナもデータも残る。
- コンテナ削除: `docker compose down`(データは残る)。
- **危険: `docker compose down -v` はボリュームごと削除するため、`cards` テーブルを含むすべてのデータが消える。通常は使わないこと。** 実行した場合は、下の手順でテーブルを作り直す必要がある。
- 接続確認: `docker compose exec db psql -U kanban -d kanban -c "select version();"`
- **ホスト側ポートの変更**(5432 が使用中の場合など): 環境変数 `DB_PORT` を設定する。docker compose と Spring Boot の両方が同じ変数を読むため、同じシェルで実行する。
  ```powershell
  $env:DB_PORT=5433
  docker compose up -d --wait
  cd backend; .\gradlew.bat test
  ```
- 接続情報の既定値は `kanban`(DB 名・ユーザー・パスワード)で、ローカル開発専用。`DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASSWORD` で上書きできる(設定は `backend/src/main/resources/application.properties`)。

### cards テーブルの作成(手動・初回のみ)

`docker-compose.yml` のサービス名は `db`、データベース名とユーザー名は `kanban` である。リポジトリのルートで、PowerShell から実行する。

> **未検証**: 次のコマンドは、末尾に `-f -` を追加した修正後の形では実行していない(テーブルが作成済みのため)。

```powershell
# 日本語のコメントが文字化けしないよう、UTF-8 で読み込み・送信する
$OutputEncoding = New-Object System.Text.UTF8Encoding($false)
Get-Content db\schema.sql -Encoding UTF8 | docker compose exec -T db psql -U kanban -d kanban -v ON_ERROR_STOP=1 --single-transaction -f -
```

- PowerShell は `<` によるファイルの入力リダイレクトが使えないため、`Get-Content` から渡す。`-T` は、パイプで入力するときに必要な指定である。
- `-f -` は、パイプで渡した内容(標準入力)を SQL として読み込む指定である。`--single-transaction` は、`-f` または `-c` を指定した場合に働く。
- `ON_ERROR_STOP=1` と `--single-transaction` により、エラーが出たら途中で止まり、作成処理は取り消される。
- **既に `cards` テーブルがある状態で実行すると、エラーになる**(上書きはしない)。作成済みの場合は実行しない。
- 確認: `docker compose exec db psql -U kanban -d kanban -c "\d cards"`(7つのカラム、制約、インデックスが表示される)。件数の確認は `-c "SELECT COUNT(*) FROM cards;"`。

### テストデータの投入(手動)

`cards` テーブルが空の場合だけ、サンプルデータ5件を投入する。リポジトリのルートで、PowerShell から実行する。

```powershell
# 日本語が文字化けしないよう、UTF-8 で表示・送信する
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = New-Object System.Text.UTF8Encoding($false)
Get-Content db\seed.sql -Encoding UTF8 | docker compose exec -T db psql -U kanban -d kanban -v ON_ERROR_STOP=1 --single-transaction -f -
```

- 空のテーブルへの投入は、2026-12-01 に Windows PowerShell 5.1 で確認した(5行が表示され、`INSERT 0 5`)。
- 期限は、実行した日(データベースの日付。この環境は UTC)を基準に決まる。
- データが1件以上ある場合は、何も追加しない作りである(`INSERT 0 0` となる想定。**この場合の実行は未検証**)。

### API の確認

サーバーを起動した状態で、別のターミナル(PowerShell)から実行する。

```powershell
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8   # 日本語の文字化けを防ぐ
curl.exe -i -H "Accept: application/json" http://127.0.0.1:8080/api/cards     # 一覧取得
curl.exe -i -H "Accept: application/json" http://127.0.0.1:8080/api/cards/8   # 1件取得
```

- `8` は、2026-12-01 に確認した環境の `id` である。**`id` は環境によって異なるため、一覧取得の結果にある `id` に置き換える。**
- 返る項目、エラー(400・404)と、404 の確認に使う `id` の調べ方は、[API_DESIGN.md](./API_DESIGN.md) を参照する。
