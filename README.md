# AIcourse

## 概要

ToDo・進行中・完了の3列でタスクを管理する、カンバン方式の**タスク管理ボード**である。プログラミングの**学習用プロジェクト**で、次の2つを目的とする。

- **アプリの目的:** 個人のタスクの進み具合を、一目で分かるようにする。
- **学習の目的:** 要件定義と設計から実装までを経験し、「画面 → API → データベース」という Web アプリの構成と、Issue・Pull Request を使う開発の進め方を学ぶ。

## 2つの画面(現行アプリと React 版)

このリポジトリには、**別々に動く2つの画面**がある。データは共有しない。

| 項目 | 現行アプリ(localStorage 版) | React 版 |
|---|---|---|
| 場所 | `index.html` / `script.js` / `style.css` | `frontend/` |
| できること | カードの追加・編集・削除・移動などの操作 | **表示・登録・更新**(カードの表示、各列からの新規登録、詳細モーダルでの編集・完了・列の移動、ドラッグ&ドロップでの移動・並べ替え、優先度順・期限順の表示ソート、詳細モーダルからの削除。期限切れの強調などは未実装) |
| データの保存先 | ブラウザの localStorage | PostgreSQL(REST API 経由で読み取り・登録する) |
| 起動 | `index.html` をブラウザで開く | データベース、backend、frontend の起動が必要 |

## 機能の実装状況(2026-12-23時点)

### 画面

| 機能 | 現行アプリ | React 版 |
|---|---|---|
| 3列表示 | 実装済み | 実装済み(列ごとの件数も表示) |
| カードの追加(登録) | 実装済み | 実装済み(各列の登録フォーム。Issue #13) |
| カードの編集 | 実装済み(タイトル) | 実装済み(詳細モーダルで、タイトル・詳細内容・期限・優先度。Issue #15) |
| カードの削除 | 実装済み | 実装済み(詳細モーダルから。確認ダイアログあり。物理削除。Issue #19) |
| 列の移動 | 実装済み(矢印ボタン) | 実装済み(詳細モーダルのステータス変更と「完了にする」(Issue #15)、ドラッグ&ドロップ(Issue #17)。矢印ボタンは未実装) |
| 同じ列内の並べ替え | 実装済み(ドラッグ&ドロップ) | 実装済み(ドラッグ&ドロップ。Issue #17。↑ ↓ ボタンは、Issue #15 で実装し、Issue #17 で廃止した) |
| ドラッグ&ドロップでの移動・並べ替え | 実装済み | 実装済み(列内・列間。Issue #17) |
| 表示ソート(優先度順・期限順) | なし | 実装済み(表示だけで、DB の並び順は変わらない。Issue #17) |
| 優先度・詳細内容 | なし | 実装済み(Issue #15) |
| 期限の表示 | 実装済み | 実装済み |
| 期限の設定(追加時) | 実装済み | 実装済み(登録フォームの期限欄) |
| 期限の変更・削除 | 実装済み | 実装済み(詳細モーダルで変更。空にすると期限なし。Issue #15) |
| 期限切れの強調 | 実装済み | 未実装 |
| データの保存 | 実装済み(自動保存) | 登録・更新・削除の結果は PostgreSQL に反映される |
| 読み込み中・エラー・0件の表示 | (通信しないため対象外) | 実装済み |

### REST API(`backend/`)

| 操作 | 状況 |
|---|---|
| カードの一覧取得、列(`listId`)での絞り込み、1件取得 | 実装済み |
| カードの登録(`POST /api/cards`) | 実装済み |
| カードの更新(`PUT /api/cards/{id}`)と、並び替え・列間の移動(`PUT /api/cards/{id}/position`。別の列へは、任意の `listId` を指定) | 実装済み(Issue #15。列間の移動は Issue #17) |
| カードの削除(`DELETE /api/cards/{id}`) | 実装済み(Issue #19) |

完了条件と画面の詳細は、[FUNCTIONAL_REQUIREMENTS.md](./FUNCTIONAL_REQUIREMENTS.md) と [SCREEN_DESIGN.md](./SCREEN_DESIGN.md) を参照する。

## 主な使用技術

| 分類 | 技術 |
|---|---|
| 現行アプリ | HTML、CSS、JavaScript |
| フロントエンド | React、TypeScript、Vite、Tailwind CSS |
| バックエンド | Java 25、Spring Boot、Gradle、REST API |
| データベース | PostgreSQL 16(Docker) |
| 開発の管理 | Git、GitHub |

バージョンと役割の詳細は、[TECH_STACK.md](./TECH_STACK.md) を参照する。

## ディレクトリ構成

ルート直下はすべて、その下の階層は主なディレクトリを示す。`node_modules/` や `build/` などの生成ファイルは含めない。

```
AIcourse/
├── .claude/                    # Claude Code の設定(skills/: プロジェクトのスキル)
├── .github/                    # Issue と Pull Request のテンプレート
├── backend/                    # REST API(Spring Boot)
│   ├── gradle/                 #   Gradle Wrapper
│   └── src/                    #   main: 本体、test: 自動テスト
├── db/                         # テーブル作成とテストデータの SQL
├── frontend/                   # React 版の画面
│   ├── public/                 #   アイコンなどの静的ファイル
│   └── src/                    #   API 呼び出し、画面の部品、型
├── scripts/                    # 開発用のスクリプト(品質チェックの一括実行)
├── .gitignore                  # Git の管理対象から除外する指定
├── index.html                  # 現行アプリの画面の構造
├── script.js                   # 現行アプリの動き(操作、保存)
├── style.css                   # 現行アプリの見た目
├── docker-compose.yml          # PostgreSQL の起動設定
├── README.md                   # 概要と開発手順(本書)
├── CLAUDE.md                   # 開発の運用ルール
├── REQUIREMENTS.md             # 要件定義書
├── FUNCTIONAL_REQUIREMENTS.md  # 機能要件と完了条件
├── SCREEN_DESIGN.md            # 画面設計
├── DATABASE_DESIGN.md          # データの設計
├── API_DESIGN.md               # API の設計
└── TECH_STACK.md               # 使用技術とバージョン
```

## 開発環境の前提条件

| 使うもの | 必要な場面 |
|---|---|
| Chrome または Edge | 画面の利用 |
| Git | 履歴の管理 |
| JDK 25 | backend の実行とテスト(Gradle は Wrapper を使うため、別途の導入は不要) |
| Docker Desktop | PostgreSQL の起動 |
| Node.js と npm | frontend の開発・ビルド |

起動と停止の手順は、下の「バックエンド」と「フロントエンド」の節を参照する。**データベースを起動する前に、「セキュリティ上の注意」を読むこと。**

## ドキュメント

- [REQUIREMENTS.md](./REQUIREMENTS.md) — 要件定義書(プロジェクト概要・非機能要件・制約事項・将来拡張候補)
- [FUNCTIONAL_REQUIREMENTS.md](./FUNCTIONAL_REQUIREMENTS.md) — 機能要件・受け入れ基準・ユースケース
- [SCREEN_DESIGN.md](./SCREEN_DESIGN.md) — 画面設計(現行アプリ: localStorage 版の S1・D1・D2、React 版: 表示と登録の S1-R)
- [DATABASE_DESIGN.md](./DATABASE_DESIGN.md) — データ保存方式(localStorage)・データ構造、PostgreSQL のテーブル設計(現行アプリとは未連携。React 版が読み取りと登録で連携)
- [TECH_STACK.md](./TECH_STACK.md) — 使用技術・バージョンとその役割
- [API_DESIGN.md](./API_DESIGN.md) — カードの API の設計(読み取り: 一覧取得、`listId` による列の絞り込み、1件取得。登録: `POST /api/cards`)
- [db/schema.sql](./db/schema.sql) — PostgreSQL の `cards` テーブルを作成する SQL(手動で実行する)
- [db/seed.sql](./db/seed.sql) — 動作確認用のテストデータを投入する SQL(手動で実行する)

## 開発の運用ルール

開発は「Issue → ブランチ → Pull Request → `main` へマージ」の順に進める。`main` への直接の変更は行わない。

- [CLAUDE.md](./CLAUDE.md) — ブランチ・Issue・コミット・テストなどの開発ルール
- [Issue テンプレート](./.github/ISSUE_TEMPLATE/task.md) — Issue を作成するときの形式
- [Pull Request テンプレート](./.github/pull_request_template.md) — Pull Request を作成するときの形式

## 現在の状況(2026-12-25 に更新。各項目の日付に注意)

- **2026-12-25 時点(Issue #21。品質チェック)**: 一括実行スクリプト `scripts/quality-check.ps1` と、スキル `quality-check` を追加した(「品質チェック(一括実行)」)。
  - **正常系(スキル `quality-check` から `-Target all` で実行)**: 終了コード 0。frontend は lint(既知の警告 1 件 `src/App.tsx:68:5`)と build が成功した。backend は 403 件(A 398 件 + B 5 件)が成功した(失敗 0、エラー 0、スキップ 0)。
  - **Docker Desktop が停止している場合(`-Target backend`)**: test A と B は「未実行」と理由を表示し、終了コード 1 になった。
  - **異常系(確認用の一時ファイル 2 つを作り、確認後に削除した)**: 終了コード 1。lint と build は、失敗とファイル・行を表示した。test A は 399 件中 1 件の失敗を、テスト名、メッセージ、行とともに表示し、B は「未実行」になった。削除後の再実行は、すべて成功した。
  - **DB**: `kanban` は 32 件、IDENTITY 336 / true で、内容の MD5 は 2026-12-23 の記録と一致した。`kanban_test` は 0 件で、IDENTITY は 673 から 1246 に進んだ(3 回の実行による)。
  - **未確認**: コンパイルエラーの場合の表示、`node_modules` がない場合の「未実行」の表示。
- **2026-12-23 時点(Issue #19。カードの削除)**: `DELETE /api/cards/{id}`(物理削除。同じ列の `position` を詰め直す)と、React 版の詳細モーダルからの削除(確認ダイアログ、処理中の操作制限、エラー表示)を実装した。DB のスキーマは変更していない。
  - **backend の自動テスト: 合計 403 件が成功(失敗 0、エラー 0、スキップ 0)。** 接続先の異なる2回の実行の合計(A 398 件は `kanban_test`、B 5 件は `kanban`)。削除専用は 17 件。
  - **frontend**: 型チェック、lint、ビルドが成功した。lint の警告は、既知の 1 件(`src/App.tsx:68:5`)だけである。
  - **ブラウザ(ユーザーの操作と報告)**: 削除、キャンセル、二重操作の防止(ダブルクリック、保存中と削除中の無効化)、通信失敗と 404 の表示、既存の機能を確認した。
  - **DB(読み取り専用の SQL)**: 確認用カードの行がなくなり、`kanban` は 32 件、IDENTITY 336 / true。既存の 32 件の MD5 は開始前と一致した。`kanban_test` は 0 件、IDENTITY 673 / true。
  - **コードの確認のみ**: 保存中と削除中の Esc の無効化。
  - **未確認(5項目)**: (1) 保存中の Esc の無効化、(2) 削除中の Esc の無効化、(3) 削除後の一覧再取得の失敗の表示、(4) 500 エラー、(5) 削除の途中で失敗した場合の取り消し。
  - 詳細は、[API_DESIGN.md](./API_DESIGN.md) の「11.7」を参照する。
- **2026-12-22 時点(Issue #17。ドラッグ&ドロップと表示ソート)**: `PUT /api/cards/{id}/position` に、任意の `listId` を追加し(別の列への移動)、React 版に、ドラッグ&ドロップ(列内・列間。挿入位置の線、移動先の列の強調)と、優先度順・期限順の表示ソートを実装した。↑ ↓ ボタンは廃止した。表示ソートは表示だけで、DB の並び順は変わらない。DB のスキーマは変更していない。
  - **backend の自動テスト: 386 件(既存の 339 件を含む。追加 47 件。A 381 件 + B 5 件)が成功。失敗 0、エラー 0、スキップ 0。** 実行方法は「推奨する実行手順(2 段階)」の関数を使った実行用スクリプト(`--offline` 付き。README のコードのままの実行ではない)。
  - **frontend**: 型チェック(`tsc -b`)、lint(oxlint)、ビルド(`vite build`)が成功した。lint の警告は、既知の 1 件(`src/App.tsx:68:5`)だけで、増えていない。ソート関数の使い捨てテスト(リポジトリ外)は、8 件が成功した。frontend に、自動テストの環境はない。
  - **ブラウザ(ユーザーの操作と報告)と DB の確認**: ドラッグ&ドロップ(同じ列、別の列)、既存機能(完了、編集、ステータス変更)、優先度順・期限順の表示ソート、ソート中のドラッグ禁止、手動順への復帰が合格した。ブラウザの実際の通信で、移動 API の PUT が 200 を返したことを確認した。DB は、読み取り専用の SQL で、`kanban` が 32 件(todo 19、doing 6、done 7)、IDENTITY 334 / true、`kanban_test` が 0 件、IDENTITY 482 / true であること、確認用カード(ID 333、334)以外の既存の 30 件が、MD5 の対象の 7 カラムで変わっていないことを確認した(`description` と `priority` は、比較の対象外)。基準値と内訳は、[API_DESIGN.md](./API_DESIGN.md) の「10.9」と [SCREEN_DESIGN.md](./SCREEN_DESIGN.md) を参照する。
  - **未確認(合格扱いにしていない)**: `curl.exe` による個別の確認(`listId` 付きの PUT を含む)、カードがない列への移動(ブラウザ)、登録フォーム(変更後)、移動 API の失敗時と一覧の再取得の失敗時の画面、移動の通信中・再取得中の操作の制限、Firefox など Chromium 以外、列をまたぐ移動の途中失敗時のロールバックの実動作(API_DESIGN.md の U12)、バックアップからの実際の復元(Issue #15)。
- **2026-12-21 時点(Issue #15。カードの更新機能)**: 更新 API(`PUT /api/cards/{id}`、`PUT /api/cards/{id}/position`)と、React 版の詳細モーダル(編集、ステータス変更、完了にする)、↑ ↓ ボタンによる並べ替えを実装した。`cards` テーブルに `description` と `priority` を追加し(既存のデータは維持。変更の前に、`pg_dump` とボリュームの tar で、リポジトリ外に復元可能なバックアップを取得した)、GET と POST の応答は 9 項目になった。PostgreSQL の公開先は、`127.0.0.1` に限定した。
  - **backend の自動テスト: 339 件(A 334 件 + B 5 件)が成功。失敗 0、エラー 0、スキップ 0。** 接続先の違う 2 回の実行の合計である(下の「推奨する実行手順(2 段階)」。A は `kanban_test`、B は `kanban` への読み取りのみ)。既存の GET・POST のテストも成功した。
  - **frontend は、型チェック(`tsc -b`)、lint(oxlint)、ビルド(`vite build`)が、いずれも終了コード 0** だった。lint の警告は、既知の 1 件(`src/App.tsx:68:5`)だけで、増えていない。
  - **ブラウザ(ユーザーの操作と報告)と SQL での確認(合格)**: 詳細モーダル、4 項目の編集と保存、開き直したときの入力の保持、↑ ↓ での並べ替えと元の順序への復帰、列の末尾での ↓ の無効化、ステータス変更(進行中)、「完了にする」と、完了済みのカードでのボタンの無効化、空のタイトルの入力チェック(PUT が 0 件)、日本語 IME の変換確定で保存されないこと、確定後の Enter での保存(PUT 200)、再読み込み後の内容の保持。Claude Code が、DB を読み取り専用の SQL で照合した。
  - **既存の 30 件は、変更前のバックアップと比べて、差異 0 件**(`position` を含む全カラム。各列の並び順も同じ)だった。DB の基準値と、確認の内訳は、[DATABASE_DESIGN.md](./DATABASE_DESIGN.md) の「4.8」と [API_DESIGN.md](./API_DESIGN.md) の「10.9」を参照する。
  - **未確認(合格扱いにしていない)**: 途中で失敗したときのロールバック(U7)、保存中・並べ替え中の操作の抑止、通信失敗時のエラー表示、保存成功後の一覧の再取得の失敗(琥珀色の警告)、Esc キーでの操作、HTTP 400・404 の画面表示、バックアップからの実際の復元、別の端末からの DB への接続、`curl.exe` による PUT の直接確認(ブラウザの Network で、PUT 200 と GET 200 は確認した)。既存の登録フォームの IME の再確認は、Issue #13 で確認済みのため省略した。


- **2026-12-18 時点(Issue #13)**: カードの登録(`POST /api/cards`)と、React 版の各列の登録フォームを実装した。更新・削除は未実装。以下の項目のうち、日付つきの記録(2026-12-05〜12-07)は、当時の状態であり、現在の状態とは異なる場合がある。
- **2026-12-19 時点(Issue #13 の最終検証)**: backend の自動テストは 8 クラス 264 件で、失敗 0、エラー 0、スキップ 0 だった。**単一の全件実行ではなく、接続先の違う 2 回の実行の合計**である。
  - A: `card` パッケージの 6 クラス 259 件。DB 接続先を `kanban_test` とする環境設定で実行した。
  - B: `DatabaseConnectionTest` と `KanbanBackendApplicationTests` の 2 クラス 5 件。`DB_NAME` など、接続先やテストの実行条件を上書きする環境変数を設定せずに実行した。
  - A の前に、安全確認のため、`CardApiEmptyDatabaseTest` だけ(4 件。A0)を実行した。A0 の 4 件は A の 259 件に含まれ、**264 件には重複して加算していない**。
  - 通常のデータベース `kanban` は、件数・内容とも変わらず、IDENTITY の状態(`last_value`、`is_called`)も **`332/true` のまま**変わらなかった。
  - テスト専用の `kanban_test` は、`cards` が 0 件のままだった。一方、IDENTITY の状態は **`80/true` から `182/true` に進んだ**(A のテスト(`CardApiTest` を含む)が `kanban_test` に行を追加して取り消したため。進行は許容している)。`kanban` の IDENTITY は進まず、`kanban_test` の IDENTITY は進んだ、という違いがある。
  - frontend は、型チェック(`tsc -b`)、lint(oxlint)、ビルド(`vite build`)が、いずれも終了コード 0 だった。lint の警告 1 件(`src/App.tsx:68:5`、`react(set-state-in-effect)`)は、修正も抑制もせず、残っている。
  - 画面確認では、進行中列と完了列でのタイトル欄の Enter による登録に成功した。**400 の拒否の表示(S1)と、500 などの表示(S4)の画面確認は、未実施・未確認**である。415 の画面確認(S2)は、省略した。
  - 確認の内訳は、[API_DESIGN.md](./API_DESIGN.md) の「9.12」と、[SCREEN_DESIGN.md](./SCREEN_DESIGN.md) の S1-R を参照する。下の「71 件」は、Issue #7〜#9 の時点の記録である。
- 現行の画面(`index.html`)は、引き続き **localStorage** にデータを保存する。PostgreSQL は使っていない。
- **React 版の画面(`frontend/`。React + Vite + TypeScript + Tailwind CSS)を追加した(Issue #9)。** `GET /api/cards` で取得したカードを、3 列に表示する(Issue #9 の時点では表示するだけで、追加・編集・削除・ドラッグ&ドロップ・並べ替え・期限切れの強調は未実装だった。**2026-12-18 時点で、追加(登録)は実装済み**(Issue #13)。編集・削除・ドラッグ&ドロップ・並べ替え・期限切れの強調は未実装)。現行の `index.html` とは別のもので、現行アプリは変更していない。ブラウザでの目視確認(表示、読み込み中、通信失敗、0 件、backend 停止時の HTTP 502 の表示)は済み。**HTTP 500 の表示は未確認**。5173(frontend)と 8080(backend)の競合時の動作(別ポートで起動せず、終了コード 1 で終了)は、実際に確認した。手順は、下の「フロントエンド(React + Vite)の開発手順」。
- カードの**読み取り API**(一覧取得、`listId` による列の絞り込み、1件取得)を実装した(Controller・Service・Repository の 3 層)。通常の自動テストは 71 件が成功し、実際の HTTP 通信 21 ケースも成功した。カードが 0 件の場合の確認は、テスト専用データベース `kanban_test` を使う空 DB 専用テスト 4 件(別に実行)で成功した。2026-12-04 には、`kanban_test` に接続した Spring Boot への実際の HTTP 通信 4 ケースでも、200 と空の配列 `[]` を確認した。確認方法ごとの内訳は [API_DESIGN.md](./API_DESIGN.md) の「8.4 確認の状況(2026-12-03)」と「8.5 確認の状況(2026-12-04)」。backend のテストは、Issue #9 の作業後の 2026-12-06 にも再実行し(backend は無変更)、同じ結果(成功 71 件、失敗 0、エラー 0、スキップ 2。終了コード 0)だった。ログの警告 1 件の内容と、スキップの正確な理由は、未確認。
- `cards` テーブルには、`db/seed.sql` で投入したサンプルデータ5件を、今後の学習と確認に活用するため残している(2026-12-03 の時点も、2026-12-04 の確認でも5件で、内容は変わっていない。今後の操作で変わる)。テスト専用の空のデータベース `kanban_test` も作成した。
- 2026-12-05 に、React 版の表示確認のため、SQL で試験データ 3 件(id 156、157、158。タイトルは「確認用: 〜」)を追加した。**2026-12-05 時点の `cards` は 8 件(サンプル 5 件 + 試験データ 3 件)だった。** その後の動作確認で、テストカードを登録しており、現在の件数は 8 件より多い(件数は操作で変わるため、ここには書かない)。 試験データは、`db/seed.sql` のサンプルとは別のもので、削除せずに残している(今後の操作で変わる)。
- **PostgreSQL のポート(5432 番)は、このパソコン内(`127.0.0.1`)だけに公開する設定にした(Issue #15。2026-12-21)。** 使う前に、下の「セキュリティ上の注意」を読むこと。
- **登録の API(`POST /api/cards`)は実装済み(Issue #13)。更新の API(`PUT /api/cards/{id}`、`PUT /api/cards/{id}/position`)も実装済み(Issue #15)。削除の API(`DELETE /api/cards/{id}`)も実装済み(Issue #19)。フロントエンドとバックエンドの連携は、読み取り、登録、更新、削除(React 版の表示、登録フォーム、詳細モーダル、ドラッグ&ドロップ。↑ ↓ ボタンは、Issue #17 で廃止した)である。**

## セキュリティ上の注意(PostgreSQL のポート公開)

- **API とデータベースの公開範囲は、別である。**
  - API(Spring Boot、8080 番)は、起動オプション `--server.address=127.0.0.1` を指定したときだけ、このパソコン内からの接続に限定される。**常に強制される設定ではない**(指定を忘れると、限定されない)。
  - PostgreSQL(Docker、5432 番)の公開範囲は、API の起動オプションでは変わらない。
- PostgreSQL のポート(既定 5432)は、`docker-compose.yml` で **`127.0.0.1` だけに公開する設定**にした(`"127.0.0.1:${DB_PORT:-5432}:5432"`。Issue #15)。2026-12-21 に、コンテナを再作成して、`docker port kanban-db` が `127.0.0.1:5432` であることと、5432 番の待ち受けが `127.0.0.1` だけであることを確認した。**別の端末からの接続の試験は、未実施**である。
- **開発用の固定パスワード**(このリポジトリに書かれているもの)を使っており、**DB ユーザー(`kanban`)はスーパーユーザー**である。
- ポートを限定していても、**このパソコンを使う他のプログラムやユーザーは、接続できる**。
- **信頼できないネットワーク(公共の Wi-Fi など)では使わない。** ネットワークの種類を Private に変えるだけでは、安全は保証されない。信頼できないネットワークを Private に変更することは、推奨しない。
- **DB を使わないときは、DB コンテナを停止することを推奨する**(`docker compose stop`。コンテナもデータも残る)。
- 以前は、すべてのネットワークインターフェースに公開される設定だった。`127.0.0.1` への限定は、Issue #15 で行った。

## 品質チェック(一括実行)

frontend の lint・build と、backend のテストを、1 つのコマンドで実行する(Issue #21)。リポジトリのルートで、PowerShell から実行する。

```powershell
powershell -NoProfile -ExecutionPolicy RemoteSigned -File scripts\quality-check.ps1                    # すべて
powershell -NoProfile -ExecutionPolicy RemoteSigned -File scripts\quality-check.ps1 -Target frontend   # lint と build だけ(DB は不要)
powershell -NoProfile -ExecutionPolicy RemoteSigned -File scripts\quality-check.ps1 -Target backend    # backend のテストだけ
```

**前提**
- frontend: `npm install` が済んでいること。
- backend: DB コンテナが起動していること(`docker compose up -d --wait db`)と、`cards` テーブル、テスト専用データベース `kanban_test` があること。

**結果**
- 項目(`frontend lint`、`frontend build`、`backend test A`、`backend test B`)ごとに、「成功」「失敗」「未実行」と、問題箇所(ファイルと行、失敗したテスト名とメッセージ)を表示する。
- すべて成功なら終了コード 0、失敗または未実行があれば 1。lint の警告だけの場合は成功とし、件数と場所を表示する。
- ログと結果の XML は、`quality-reports/<日時>/` に保存する(Git の管理対象外)。

**backend の安全確認**
- 下の「テストの実行」の節の「事前確認」と同じ関数で接続先を確認し、問題があればテストを実行しない(「未実行」)。
- 実行の前後で、`kanban` の件数・内容・IDENTITY が変わらないこと、`kanban_test` が 0 件のままであることを確認する。
- 事前確認の関数と状態取得の関数は、README とスクリプトの両方にある。**片方を変えるときは、もう片方も変える。**

**「推奨する実行手順(2 段階)」との違い**
- クラスごとの期待件数は照合しない。失敗・エラー・スキップが 0 で、実行件数が 1 件以上であることを確認し、件数を表示する。**テストが一部減っても自動では検出できない**ため、件数を前回と比べる。
- A が成功した場合は、続けて B を実行する(A の結果 XML は、B の前にログのフォルダへ控える)。

**Claude Code から使う場合**は、プロジェクト内のスキル `quality-check`([.claude/skills/quality-check/SKILL.md](./.claude/skills/quality-check/SKILL.md))を呼び出す(`/quality-check`)。

## バックエンド(PostgreSQL + Spring Boot)の開発手順

前提: JDK 25 がインストールされていること。Docker Desktop が起動していること。

```powershell
docker compose up -d --wait   # PostgreSQL 16 を起動(healthy まで待つ)
cd backend
# 自動テストは、ここでは実行しない。接続先の事前確認を通すため、下の「テストの実行」の節の「推奨する実行手順(2 段階)」に従う
.\gradlew.bat bootRun --args='--server.address=127.0.0.1'   # 起動(http://127.0.0.1:8080/actuator/health)
```

- **起動するときは `--args='--server.address=127.0.0.1'` を必ず指定する。** このパソコン内からの接続だけを受け付ける指定である。付けずに起動すると、接続元は限定されない。API にはログイン機能がない。これは API(8080 番)の話で、PostgreSQL(5432 番)の公開範囲とは別である(「セキュリティ上の注意」)。
- **確認が終わったら、サーバーを停止する。** 起動したターミナルで `Ctrl+C` を押す(この停止操作は、2026-12-01 の作業では未確認)。
- **DB を先に起動すること。** `DatabaseConnectionTest` と `CardApiTest` は実際に PostgreSQL へ接続するため、DB が停止中だと失敗する。`cards` テーブルへのアクセス確認(`canAccessCardsTable`)と API のテストは、テーブルを作成してからでないと失敗する。空 DB 専用テストは、さらに、テスト専用データベース `kanban_test`(下の手順で作成)が必要である。
- 通常の自動テストは、2026-12-03 に 71 件が成功した(`CardApiEmptyDatabaseTest` は、結果 XML 上 2 件スキップ。スキップは成功ではない)。空 DB 専用テストは、別に実行し、4 件が成功した(「テストの実行」)。これらは 2026-12-03 時点の記録で、詳しい検証記録は [API_DESIGN.md](./API_DESIGN.md) の「8.4 確認の状況(2026-12-03)」を参照する。`CardApiTest` が追加した行は、テストの終了時に取り消される(自動採番の番号は進む)。
- **通常の停止は `docker compose stop`。** コンテナもデータも残る。
- コンテナ削除: `docker compose down`(データは残る)。
- **危険: `docker compose down -v` はボリュームごと削除するため、`cards` テーブルを含むすべてのデータが消える(`kanban` と、後述の `kanban_test` の両方)。通常は使わないこと。** 実行した場合は、下の手順でテーブルを作り直す必要がある(`kanban_test` も、後述の手順で作り直す)。
- 接続確認: `docker compose exec db psql -U kanban -d kanban -c "select version();"`
- **ホスト側ポートの変更**(5432 が使用中の場合など。**通常は使わない**): 環境変数 `DB_PORT` を設定する。docker compose と Spring Boot の両方が同じ変数を読むため、同じシェルで実行する。**[この形では未実行]**(2026-12-03 には、この手順を実行していない)
  ```powershell
  $env:DB_PORT=5433
  docker compose up -d --wait
  ```
  - **5433 番(既定以外のポート)での通常のテストと空 DB 専用テストは、「テストの実行」で整備した手順の対象外である。** その手順の事前確認(`Test-TestConnectionTarget`)は、**`DB_PORT` が未設定で、公開ポートが 5432 番であること(既定の構成)**を前提にしており、5433 番専用の事前確認は用意していない。5433 番に変更している間は、**テストを実行しない**(「テストの実行」の手順を実行しても、事前確認が「環境変数が設定されています: DB_PORT」「公開ポートが 5432 番ではありません」と報告し、テストを実行せずに止まる。意図した動作である)。
  - **通常のテストは、下の手順で既定の 5432 番に戻し、戻ったことを確認したうえで、「テストの実行」の節に従う。**
  - **既定の 5432 番に戻す方法** **[この形では未実行]**(`DB_PORT` の解除と、公開ポートの復元。戻ったことを確認できるまで、次の操作に進まない)
    ```powershell
    Remove-Item Env:DB_PORT -ErrorAction SilentlyContinue   # このシェルの DB_PORT を解除する(以降の bootRun や通常テストが、5432 番に接続する)
    docker compose up -d --wait                              # 公開ポートを 5432 番に戻して起動する(healthy まで待つ)
    if ($LASTEXITCODE -ne 0) {
      "docker compose up に失敗しました(終了コード $LASTEXITCODE)。5432 番が使用中の場合などが考えられます。テストを実行せず、原因を確認してください"
    }
    else {
      $dbState = docker inspect kanban-db --format '{{.State.Status}}/{{.State.Health.Status}}'
      $stateExit = $LASTEXITCODE
      $portsJson = docker inspect kanban-db --format '{{json .NetworkSettings.Ports}}'
      $portsExit = $LASTEXITCODE
      if ($stateExit -ne 0 -or $portsExit -ne 0) { "コンテナの状態または公開ポートを取得できません。テストを実行しません" }
      else {
        $hostPorts = @((($portsJson | ConvertFrom-Json).'5432/tcp') | ForEach-Object { $_.HostPort } | Select-Object -Unique)
        "コンテナ: $dbState / 公開ポート: $($hostPorts -join ', ') / DB_PORT: " + $(if ($env:DB_PORT) { "設定あり" } else { "未設定" })
        if ($dbState -eq 'running/healthy' -and $hostPorts.Count -eq 1 -and $hostPorts[0] -eq '5432' -and -not $env:DB_PORT) { "既定の構成(5432 番)に戻りました。「テストの実行」の手順に進めます" }
        else { "既定の構成に戻ったことを確認できません。テストを実行しません" }
      }
    }
    ```
  - **次の操作に進む条件:** ① `docker compose up -d --wait` が成功した(終了コード 0)。② 公開ポートが 5432 番に戻った。③ コンテナが `running/healthy` である。④ `DB_PORT` が未設定である。**5432 番が使用中の場合や、起動・確認に失敗した場合は、テストを実行しない。**
  - **注意事項:**
    - `DB_PORT` を変えて `docker compose up -d` を実行すると、公開ポートの設定が変わるため、**コンテナが再作成される**(Docker Compose の通常の動作で、この環境では未確認)。コンテナ ID は変わるが、データは名前付きボリュームに残る(`kanban` も `kanban_test` も残る)。5432 番に戻すときも、同様に再作成される。**`docker compose down -v` は使わない**(データが消える)。
    - 環境変数は、そのシェルの中だけで有効である。**`DB_PORT` を解除し忘れると、同じシェルで実行する別の操作(`bootRun` など)も、5433 番に接続する。** シェルを閉じれば、解除される(別の PowerShell のウィンドウには、影響しない)。
    - ポート番号を変えても、**公開範囲(すべてのネットワークインターフェース)は変わらない**(「セキュリティ上の注意」)。
- 接続情報の既定値は `kanban`(DB 名・ユーザー・パスワード)で、ローカル開発専用。`DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASSWORD` で上書きできる(設定は `backend/src/main/resources/application.properties`)。空 DB 専用テストでは、`DB_NAME` に `kanban_test` を指定する(「テストの実行」)。通常は、これらの環境変数を設定しない。

### cards テーブルの作成(手動・初回のみ)

`docker-compose.yml` のサービス名は `db`、データベース名とユーザー名は `kanban` である。リポジトリのルートで、PowerShell から実行する。

> この形(末尾に `-f -`)は、`kanban_test` に対して 2026-12-03 に実行し、成功した(「テスト専用データベース `kanban_test` の作成」)。`kanban` には、テーブルが作成済みのため、この形では実行していない。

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

### テスト専用データベース `kanban_test` の作成(手動・初回のみ)

空のデータベースで API を確認するための、テスト専用のデータベースである。`kanban`(サンプルデータ5件)には、一切触れない。

> **表記について**
> - **[実行済み]**: 2026-12-03 に、その形(または、同じ個別のコマンド)を実行して確認したもの。
> - **[この形では未実行]**: 手順として、まとめ直した形。個別のコマンドは実行済みでも、まとめた形では実行していない。

**前提条件**
- **Docker Desktop が起動しており、`docker compose up -d --wait` で `db`(`kanban-db`)が `healthy` であること。** 起動していない場合は、下の手順は、最初の確認で失敗して止まる。
- リポジトリのルートで、PowerShell から実行する。

**個別のコマンド(いずれも [実行済み]。2026-12-03、終了コードも確認)**

| 目的 | コマンド |
|---|---|
| 既存のデータベースの確認 | `docker compose exec -T db psql -U kanban -d postgres -v ON_ERROR_STOP=1 -At -c "select count(*) from pg_database where datname = 'kanban_test'"`(0 なら、まだ存在しない) |
| 作成(管理用の `postgres` に接続。`kanban` には接続しない) | `docker compose exec -T db psql -U kanban -d postgres -v ON_ERROR_STOP=1 -c "CREATE DATABASE kanban_test;"` |
| `cards` の作成(**適用先は `kanban_test` だけ**) | `Get-Content db\schema.sql -Encoding UTF8 -ErrorAction Stop \| docker compose exec -T db psql -U kanban -d kanban_test -v ON_ERROR_STOP=1 --single-transaction -f -`(事前に `$OutputEncoding` を UTF-8 にする) |
| 作成後の確認(0 件) | `docker compose exec -T db psql -U kanban -d kanban_test -v ON_ERROR_STOP=1 -At -c "select count(*) from cards"` |

**まとめた手順 [この形では未実行]**(`$OutputEncoding` は、変更前の値を保存し、成功・失敗にかかわらず、最後に元へ戻す。失敗した場合は、エラーとして表示して、手順を止める)

```powershell
$savedOutputEncoding = $OutputEncoding        # 変更前の値を保存する(最後に、必ず元に戻す)
try {
  # 0. 既存のデータベースの確認: kanban_test がまだ存在しないこと。存在すれば、何もせず停止する(削除も上書きもしない)
  $existsCount = docker compose exec -T db psql -U kanban -d postgres -v ON_ERROR_STOP=1 -At -c "select count(*) from pg_database where datname = 'kanban_test'"
  if ($LASTEXITCODE -ne 0) { throw "kanban_test の存在確認に失敗しました(終了コード $LASTEXITCODE)。Docker が起動しているか確認してください" }
  if ($existsCount -ne '0') { throw "kanban_test はすでに存在します。何もせず停止します" }

  # 1. 作成: 管理用の postgres データベースに接続して実行する(kanban には接続しない)
  docker compose exec -T db psql -U kanban -d postgres -v ON_ERROR_STOP=1 -c "CREATE DATABASE kanban_test;"
  if ($LASTEXITCODE -ne 0) { throw "CREATE DATABASE に失敗しました(終了コード $LASTEXITCODE)。cards の作成には進みません" }

  # 2. cards の作成: 適用先は kanban_test だけ(-d kanban_test)。日本語のコメントが化けないよう UTF-8 で送る
  $OutputEncoding = New-Object System.Text.UTF8Encoding($false)
  Get-Content db\schema.sql -Encoding UTF8 -ErrorAction Stop | docker compose exec -T db psql -U kanban -d kanban_test -v ON_ERROR_STOP=1 --single-transaction -f -
  if ($LASTEXITCODE -ne 0) { throw "schema.sql の適用に失敗しました(終了コード $LASTEXITCODE)" }

  # 3. 作成後の確認: cards が存在し、0 件であること
  $cardCount = docker compose exec -T db psql -U kanban -d kanban_test -v ON_ERROR_STOP=1 -At -c "select count(*) from cards"
  if ($LASTEXITCODE -ne 0) { throw "件数の確認に失敗しました(終了コード $LASTEXITCODE)" }
  if ($cardCount -ne '0') { throw "kanban_test の cards が 0 件ではありません($cardCount 件)。データは削除しません。内容を確認してください" }
  "kanban_test を作成しました(cards は 0 件)"
}
catch {
  "失敗: $($_.Exception.Message)"
  throw                                          # 失敗をエラーとして伝える(手順はここで止まる)
}
finally { $OutputEncoding = $savedOutputEncoding }   # 成功・失敗にかかわらず、元に戻す
```

**注意事項**
- いずれかが失敗すると、エラーが表示され、後続の処理は実行されない。**`finally` により、`$OutputEncoding` は、失敗した場合も、元の値に戻る。**
- **`CREATE DATABASE` の成功後に、`schema.sql` の適用などが失敗した場合は、空の(または、テーブルのない)`kanban_test` が残る。** 手順には、削除(`DROP DATABASE`)を含めない。削除は、データを消す操作のため、内容を確認し、自分で判断する。
- **既存の `kanban` と、そのテーブルは、削除も上書きもしない。** `kanban` には、接続しない(適用先は `-d kanban_test` と明記している)。
- `kanban_test` も、`kanban` と同じボリュームにある。**`docker compose down -v` を実行すると、両方が消える。**
- `kanban_test` には、データを登録しない(空のまま使う)。

### テストの実行(通常のテストと、空 DB 専用テスト)

> 表記は、前の節の凡例のとおり(**[実行済み]** と **[この形では未実行]**)。

> **2026-12-19 の更新:** 現在の推奨は、下の「推奨する実行手順(2 段階)」である。この節の表と、「通常のテスト」「空 DB 専用テスト」の手順・記録は、Issue #7(2026-12-03)時点のもので、**履歴として残している**。「通常のテスト」(旧手順)は、現在は推奨しない(理由は、その節の冒頭)。

| | 通常のテスト | 空 DB 専用テスト |
|---|---|---|
| 接続先 | `kanban`(`localhost:5432`) | `kanban_test`(`DB_NAME` で指定) |
| 環境変数 | すべて未設定のまま | `DB_NAME` と `RUN_EMPTY_DB_TEST` を、そのシェルの中だけで設定し、終了後に必ず元に戻す |
| 対象 | すべてのテスト(空 DB 専用テストは、スキップされる) | `CardApiEmptyDatabaseTest`(4 件。この節の手順の対象)。Issue #13 で追加した `CardCreateEmptyDatabaseTest`(5 件)は、この節の手順の対象外で、「推奨する実行手順」の A で実行する |

#### 事前確認(各手順の最初に必ず実行する。1 回だけ定義して、使い回す)

接続先が、意図した `localhost:5432` の `kanban-db` であることを確認できない場合は、**テストを実行しない**。次の関数を、リポジトリのルートで、PowerShell に貼り付けて定義する(PowerShell を閉じたら、定義し直す)。**各テスト手順は、この関数が定義されていることを確認し、定義されていなければ、テストを実行せずに止まる。**

確認する内容は、次のとおり。
1. 接続先に影響する**環境変数**が、1 つも設定されていないこと(値は表示しない)。
2. **設定ファイルなど**で、接続先が上書きされていないこと(`application.properties` が既定のままで、他の設定ファイルやテスト用の設定、ビルド設定、Gradle の設定による上書きがない)。
3. **Docker の `kanban-db` が `running/healthy`** で、**公開ポートが 5432 番**であること。

確認できない項目がある場合(ファイルを読めない、Docker が応答しないなど)も、問題として扱う。

**この事前確認は、`DB_PORT` が未設定で、公開ポートが 5432 番であること(既定の構成)を前提にしている。** 5433 番など、別のポートを使っている場合は、この節の手順は使えない(テストを実行せずに止まる)。通常のテストは、既定の 5432 番に戻したうえで、この節に従う(「ホスト側ポートの変更」の「既定の 5432 番に戻す方法」を参照)。**この事前確認は、`DB_NAME` などの環境変数が未設定であることも確認するため、環境変数を設定する前に実行する**(「推奨する実行手順」では、事前確認のあとで設定する)。

**[2026-12-21 に、この関数を、スクリプトにまとめて実行し、問題なしと判定した。それ以前は、この形では未実行](同じ趣旨の確認は、2026-12-03 に、別のスクリプトで実行済み。個別の `docker inspect` も実行済み)

```powershell
function Test-TestConnectionTarget {
  # 戻り値: 問題点の文字列の配列。空なら、意図した接続先であることを確認できた。確認できないことも、問題として返す
  $problems = New-Object System.Collections.Generic.List[string]
  try {
    # 1. 接続先に影響する環境変数(値は表示しない)
    $names = 'DB_HOST','DB_PORT','DB_NAME','DB_USER','DB_PASSWORD','RUN_EMPTY_DB_TEST','SPRING_DATASOURCE_URL','SPRING_DATASOURCE_USERNAME','SPRING_DATASOURCE_PASSWORD','SPRING_PROFILES_ACTIVE','SPRING_CONFIG_LOCATION','SPRING_CONFIG_ADDITIONAL_LOCATION','SPRING_APPLICATION_JSON','JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS','GRADLE_OPTS'
    $inUse = @($names | Where-Object { [Environment]::GetEnvironmentVariable($_) })
    if ($inUse.Count -gt 0) { $problems.Add("接続先に影響する環境変数が設定されています: $($inUse -join ', ')") }

    # 2. 設定ファイルなどによる、接続先の上書きがないこと
    $datasourceLines = @(Get-Content backend\src\main\resources\application.properties -Encoding UTF8 -ErrorAction Stop | Where-Object { $_ -match '^\s*spring\.datasource\.' })
    if ($datasourceLines -notcontains 'spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:kanban}') { $problems.Add("application.properties の接続 URL が既定と異なります") }
    if ($datasourceLines -notcontains 'spring.datasource.username=${DB_USER:kanban}') { $problems.Add("application.properties のユーザー名が既定と異なります") }
    $configFiles = @(Get-ChildItem backend\src -Recurse -File -Include application*,bootstrap*,*.yml,*.yaml,*.properties -ErrorAction Stop)
    if ($configFiles.Count -ne 1) { $problems.Add("application.properties 以外の設定ファイルがあります") }
    if (Test-Path backend\src\test\resources) { $problems.Add("backend\src\test\resources があります(テスト用の設定の可能性)") }
    $overridePattern = 'TestPropertySource|DynamicPropertySource|ActiveProfiles|System\.setProperty|spring\.datasource'
    if (@(Get-ChildItem backend\src\test -Recurse -Filter *.java -ErrorAction Stop | Select-String -Pattern $overridePattern -ErrorAction Stop).Count -gt 0) { $problems.Add("テストコードに、接続先を上書きする記述があります") }
    foreach ($buildFile in 'backend\build.gradle.kts','backend\settings.gradle.kts') {
      if (@(Select-String -Path $buildFile -Pattern 'systemProp|environment\(|jvmArgs|spring\.datasource|System\.getenv|jdbc:' -ErrorAction Stop).Count -gt 0) { $problems.Add("$buildFile に、接続先を上書きし得る記述があります") }
    }
    foreach ($gradleFile in 'backend\gradle.properties', (Join-Path $env:USERPROFILE '.gradle\gradle.properties'), (Join-Path $env:USERPROFILE '.gradle\init.gradle')) {
      if (Test-Path $gradleFile) { $problems.Add("$gradleFile があります(内容を確認してください)") }
    }

    # 3. Docker の kanban-db が running/healthy で、公開ポートが 5432 番であること
    $dbState = docker inspect kanban-db --format '{{.State.Status}}/{{.State.Health.Status}}'
    if ($LASTEXITCODE -ne 0) { $problems.Add("kanban-db の状態を取得できません(終了コード $LASTEXITCODE)") }
    elseif ($dbState -ne 'running/healthy') { $problems.Add("kanban-db が running/healthy ではありません: $dbState") }
    $portsJson = docker inspect kanban-db --format '{{json .NetworkSettings.Ports}}'
    if ($LASTEXITCODE -ne 0) { $problems.Add("kanban-db の公開ポートを取得できません(終了コード $LASTEXITCODE)") }
    else {
      $hostPorts = @((($portsJson | ConvertFrom-Json).'5432/tcp') | ForEach-Object { $_.HostPort } | Select-Object -Unique)
      if ($hostPorts.Count -ne 1 -or $hostPorts[0] -ne '5432') { $problems.Add("公開ポートが 5432 番ではありません: $($hostPorts -join ', ')") }
    }
  }
  catch { $problems.Add("確認できない項目があります(" + $_.Exception.GetType().Name + ")。意図した接続先であることを確認できないため、テストを実行しません") }
  return $problems.ToArray()
}
```

**この関数で確認できる範囲と、限界(接続先を完全に保証するものではない)**

確認できる範囲:
- 接続先に影響する環境変数(上の一覧)が、設定されていないこと。
- `application.properties` の接続設定が既定のままで、他の設定ファイル、テスト用の設定、テストコード・ビルド設定・Gradle の設定に、接続先を上書きする記述(上のパターンに当てはまるもの)がないこと。
- Docker の `kanban-db` が `running/healthy` で、ホスト側の公開ポートが 5432 番であること。

限界:
- 上の一覧やパターンに当てはまらない方法(ここに挙げていない環境変数や設定の仕組み、IDE や他のツールが渡す設定など)による上書きは、検出できない。
- `localhost` の 5432 番が、確認した `kanban-db` を指していること(別のプロセスが同じポートを使っている場合など)は、確認しない。
- 実際に接続したデータベースの名前は、この関数では確認しない(通常のテストでは `DatabaseConnectionTest` が `kanban` であることを、空 DB 専用テストではテスト自身が `kanban_test` であることを、実行時に確認する)。
- 確認できない項目は、問題として扱い、テストを実行しない(安全側の判定)。

#### 推奨する実行手順(2 段階。Issue #13 の最終検証で実行した形に基づく)

> **現在は、この手順を推奨する。** 下の「通常のテスト」(1 回で全件を実行する旧手順)は、通常のデータベース `kanban` に接続する `CardApiTest` も実行するため、**`kanban` の IDENTITY の状態(`last_value`、`is_called`)が進む**。この手順は、`kanban` の IDENTITY を進めないために、テストを 2 回に分ける。

| 実行 | 対象 | 設定する環境変数 | 接続先 | 件数(2026-12-23。Issue #19 で削除専用の 3 クラス 17 件を追加。2026-12-22 は A 381 件) |
|---|---|---|---|---|
| A | `com.example.kanban.card.*`(12 クラス) | `DB_NAME=kanban_test`、`RUN_EMPTY_DB_TEST=true`。そのシェルの中だけで設定し、`finally` で、実行前の状態に必ず戻す | DB 接続先を `kanban_test` とする環境設定 | 398 件 |
| B | `DatabaseConnectionTest`、`KanbanBackendApplicationTests`(2 クラス) | なし。ここでの「なし」は、`DB_NAME` など、接続先やテストの実行条件を上書きする環境変数(事前確認の関数が確認する対象)が未設定という意味に限る | 環境変数なし(既定は `kanban`) | 5 件 |

- A の 12 クラスには、実際に `kanban_test` へ接続するテストと、Service を差し替えるテスト、単体テストが含まれる。**12 クラスすべてが `kanban_test` に接続した、という意味ではない。**
- B で実際に `kanban` に接続したことは、`DatabaseConnectionTest` が実行時に `current_database()` で確認する。
- 合計(2026-12-19 は 264 件、2026-12-21 は 339 件 = A 334 件 + B 5 件、2026-12-22 は 386 件 = A 381 件 + B 5 件、2026-12-23 は 403 件 = A 398 件 + B 5 件)は、**接続先の違う 2 回の実行の合計**で、単一の全件実行ではない。2026-12-19 に、A の前に実行した A0(`CardApiEmptyDatabaseTest` だけ。4 件)は、A に含まれ、重複して加算していない(2026-12-21 は、A0 を実行していない)。
- **クラス構成と件数(2026-12-23 時点の期待値。2026-12-19 の 6 クラス 259 件に、Issue #15 で追加した 3 クラス 75 件(2026-12-21 は 334 件)を加え、Issue #17 で、その 3 クラスに 47 件を追加し、Issue #19 で、削除専用の 3 クラス 17 件を追加した):** A は、`CardApiEmptyDatabaseTest`(4)、`CardApiEmptyListTest`(14)、`CardApiTest`(74)、`CardCreateControllerTest`(56)、`CardCreateEmptyDatabaseTest`(5)、`CardServiceTest`(106)、`CardUpdateServiceTest`(49)、`CardUpdateControllerTest`(41)、`CardUpdateEmptyDatabaseTest`(32)、`CardDeleteControllerTest`(5)、`CardDeleteServiceTest`(2)、`CardDeleteEmptyDatabaseTest`(10)の 12 クラス 398 件。B は、`DatabaseConnectionTest`(4)、`KanbanBackendApplicationTests`(1)の 2 クラス 5 件。不足、重複、想定外のクラス、クラスごとの件数の不一致があれば、成功と判定しない。**テストを追加・削除したら、コードの `-ExpectedCounts` と、この記述を見直す。**
- `kanban_test` の IDENTITY は、A で進む(許容する)。`kanban` の IDENTITY は、進まない。

**前提**
- `kanban_test` が作成済みで、`cards` が 0 件であること(「テスト専用データベース `kanban_test` の作成」)。
- IDENTITY のシーケンス名が、PostgreSQL の既定の `cards_id_seq` であること。異なる場合は、実行前の状態を取得できず、テストを実行しない。

**手順(一般向け。構文は確認した。2026-12-21 に、この節の事前確認とブロック 1 の関数を抜き出して使い、実際に実行して成功した。ただし、下のブロック 2・3 を、この形のままで実行したわけではない [一部を実行済み。違いは、下の「2026-12-21 の実行」を参照])**
1. 上の「事前確認」の関数を、環境変数を設定する前に実行する(コードの中で実行される)。1 つでも問題があれば、テストを実行しない。
2. `kanban_test` が存在し、`cards` が 0 件であることを確認する(コードの中で確認される)。確認できなければ、テストを実行しない。
3. `kanban` と `kanban_test` の件数・内容(MD5)・IDENTITY の状態を、実行前に、読み取り専用トランザクションの SELECT で記録する(コードの中で実行される)。取得できない場合や、出力が想定と異なる場合は、テストを実行しない。
4. **A を実行する(ブロック 2)。** `cleanTest test` に `--no-build-cache` を付ける。Gradle の出力で、`test` タスクが実際に実行されたことを確認する。**`UP-TO-DATE`、`FROM-CACHE`、`NO-SOURCE` を、新しいテスト実行の成功として扱わない。** 終了コードと結果 XML(クラス構成、件数、失敗、エラー、スキップ)を確認する。環境変数は、`finally` で、実行前の状態に必ず戻す。
5. A の終了後に、`kanban` の件数・内容・IDENTITY の状態が実行前と同じであること、`kanban_test` の `cards` が 0 件のままであることを確認する(IDENTITY の進行は許容する)。
6. **A の結果(ブロック 2 が表示する集計)を、控えとして残してから、B に進む。** B の `cleanTest` は、A の結果 XML を削除する。**A に異常があれば、B には進まず、原因を確認する。**
7. **B を実行する(ブロック 3)。** 環境変数は設定しない。手順 4・5 と同じ確認を行う。

次の 3 つのコードブロックを、順に、**別々に**貼り付けて実行する。**ブロック 2(A)は、結果を表示して止まる。A の結果を確認し、記録を残してから、ブロック 3(B)を別に実行する。自動では、B に進まない。**

**ブロック 1: 共通の関数の定義(定義だけで、テストは実行しない)**

```powershell
# ---- ブロック 1: 共通の関数の定義(リポジトリのルートで、事前確認の関数と同じシェルに貼り付ける。定義だけで、テストは実行しない) ----
function Get-DbSnapshot([string]$dbName) {
  # 読み取り専用トランザクション(BEGIN TRANSACTION READ ONLY ... COMMIT)の中の SELECT だけを実行する。
  # 前提: IDENTITY のシーケンス名が、PostgreSQL の既定の cards_id_seq であること。異なる場合は取得できず、$null を返す(テストを実行しない)
  # 戻り値: 「件数|内容の MD5|IDENTITY の状態(last_value/is_called)」。psql の終了コードが 0 でない場合、
  #         または出力が想定の形(1 行。読み取り専用トランザクションであることを含む)でない場合は、$null を返す
  $sql = "BEGIN TRANSACTION READ ONLY; select (select count(*) from cards) || '|' || coalesce((select md5(string_agg(c::text, '|' order by c.id)) from cards c), '-') || '|' || (select format('%s/%s', last_value, is_called) from cards_id_seq) || '|' || current_setting('transaction_read_only'); COMMIT;"
  $out = docker compose exec -T db psql -U kanban -d $dbName -q -v ON_ERROR_STOP=1 -At -c $sql
  if ($LASTEXITCODE -ne 0) { return $null }
  $dataLines = @(@($out) | ForEach-Object { "$_" } | Where-Object { $_ -match '^\d+\|([0-9a-f]{32}|-)\|\d+/(t|f|true|false)\|on$' })
  if ($dataLines.Count -ne 1) { return $null }
  return ($dataLines[0] -replace '\|on$', '')
}

function Get-TestResultRows([datetime]$startedAt) {
  # backend\build\test-results\test の結果 XML を、クラスごとに集計する(Total は、スキップした件数を含む)
  $files = @(Get-ChildItem backend\build\test-results\test\TEST-*.xml -ErrorAction SilentlyContinue)
  return @($files | ForEach-Object {
    $s = ([xml](Get-Content $_.FullName -Raw -Encoding UTF8)).testsuite
    [pscustomobject]@{
      Class   = ($s.name -split '\.')[-1]
      Total   = [int]$s.tests
      Skipped = [int]$s.skipped
      Failed  = [int]$s.failures
      Errors  = [int]$s.errors
      Fresh   = ($_.LastWriteTime -ge $startedAt.AddSeconds(-2))     # 今回の実行で作られた XML か
    }
  })
}

function Invoke-TestRun {
  param(
    [string]$Label,             # 'A' または 'B'
    [string[]]$TestFilters,     # --tests に渡すクラス名またはパターン
    [hashtable]$TestEnv,        # このシェルの中だけで設定する環境変数(B は空)
    [hashtable]$ExpectedCounts  # 期待するクラスと件数(2026-12-19 時点。テストを追加・削除したら、見直す)
  )
  $problems = New-Object System.Collections.Generic.List[string]
  $rows = @()
  $expectedTotal = ($ExpectedCounts.Values | Measure-Object -Sum).Sum

  # 1. 事前確認(環境変数を設定する前に行う)
  if (-not (Get-Command Test-TestConnectionTarget -CommandType Function -ErrorAction SilentlyContinue)) {
    Write-Host "事前確認の関数 Test-TestConnectionTarget が定義されていません。テストを実行しません。"
    return [pscustomobject]@{ Ok = $false; Rows = $rows }
  }
  $connectionProblems = @(Test-TestConnectionTarget)
  if ($connectionProblems.Count -gt 0) {
    Write-Host "意図した接続先であることを確認できないため、テストを実行しません:"
    $connectionProblems | ForEach-Object { Write-Host "  - $_" }
    return [pscustomobject]@{ Ok = $false; Rows = $rows }
  }

  # 2. 実行前の状態(読み取り専用): kanban_test が存在し cards が 0 件であること。kanban の件数・内容・IDENTITY の状態を記録する
  $kanbanBefore = Get-DbSnapshot 'kanban'
  $testDbBefore = Get-DbSnapshot 'kanban_test'
  if ($null -eq $kanbanBefore -or $null -eq $testDbBefore) {
    Write-Host "実行前の状態を取得できません(kanban_test が存在しない場合、出力が想定と異なる場合を含む)。テストを実行しません"
    return [pscustomobject]@{ Ok = $false; Rows = $rows }
  }
  if (($testDbBefore -split '\|')[0] -ne '0') {
    Write-Host "kanban_test の cards が 0 件ではありません($testDbBefore)。テストを実行しません"
    return [pscustomobject]@{ Ok = $false; Rows = $rows }
  }
  Write-Host "実行前 kanban     : $kanbanBefore"
  Write-Host "実行前 kanban_test: $testDbBefore"

  # 3. テストの実行。環境変数は、設定前の値を保存し、成功・失敗にかかわらず finally で元に戻す
  $saved = @{}
  foreach ($k in @($TestEnv.Keys)) { $saved[$k] = [Environment]::GetEnvironmentVariable($k, 'Process') }
  $gradleArgs = @('cleanTest', 'test') + @($TestFilters | ForEach-Object { '--tests'; $_ }) + @('--no-build-cache', '--console=plain')
  $gradleExit = $null
  $runStartedAt = Get-Date
  Push-Location backend
  try {
    foreach ($k in @($TestEnv.Keys)) { [Environment]::SetEnvironmentVariable($k, $TestEnv[$k], 'Process') }
    .\gradlew.bat @gradleArgs | Tee-Object -Variable gradleOut | Out-Host
    $gradleExit = $LASTEXITCODE
  }
  finally {
    Pop-Location
    foreach ($k in @($TestEnv.Keys)) { [Environment]::SetEnvironmentVariable($k, $saved[$k], 'Process') }
  }
  Write-Host "Gradle の終了コード: $gradleExit"
  foreach ($k in @($TestEnv.Keys)) { Write-Host ("復元後: $k = " + $(if ([Environment]::GetEnvironmentVariable($k, 'Process')) { '設定あり' } else { '未設定' })) }

  # 4. 判定: 次の問題が 1 つでもあれば、成功と判定しない
  if ($null -eq $gradleExit -or $gradleExit -ne 0) { $problems.Add("Gradle の終了コードが 0 ではありません($gradleExit)") }
  # test タスクが、実際に実行されたこと(UP-TO-DATE、FROM-CACHE、NO-SOURCE、SKIPPED は、新しいテスト実行の成功として扱わない)
  $testTaskLines = @($gradleOut | ForEach-Object { "$_" } | Where-Object { $_ -match '^> Task :test(\s|$)' })
  if ($testTaskLines.Count -lt 1) { $problems.Add("test タスクの実行を、Gradle の出力から確認できません") }
  elseif (@($testTaskLines | Where-Object { $_ -match 'UP-TO-DATE|FROM-CACHE|NO-SOURCE|SKIPPED' }).Count -gt 0) { $problems.Add("test タスクが実行されていません: $($testTaskLines -join ' / ')") }
  $rows = @(Get-TestResultRows $runStartedAt)
  if ($rows.Count -eq 0) { $problems.Add("結果の XML がありません") }
  $rows | Format-Table -AutoSize | Out-Host
  $total   = ($rows | Measure-Object -Property Total   -Sum).Sum
  $skipped = ($rows | Measure-Object -Property Skipped -Sum).Sum
  $failed  = ($rows | Measure-Object -Property Failed  -Sum).Sum
  $errors  = ($rows | Measure-Object -Property Errors  -Sum).Sum
  Write-Host "実行 ${Label}: Total $total / スキップ $skipped / 失敗 $failed / エラー $errors(期待 Total $expectedTotal)"
  if (@($rows | Where-Object { -not $_.Fresh }).Count -gt 0) { $problems.Add("今回の実行結果であることを確認できない XML があります") }
  if ($failed -gt 0 -or $errors -gt 0) { $problems.Add("失敗またはエラーがあります") }
  if ($skipped -gt 0) { $problems.Add("スキップがあります。スキップは成功ではありません") }
  if ($total -ne $expectedTotal) { $problems.Add("Total が期待($expectedTotal)と一致しません($total)") }

  # クラス構成の照合: 不足、重複、想定外のクラス、クラスごとの件数の不一致は、成功と判定しない
  $actualNames   = @($rows | ForEach-Object { $_.Class })
  $expectedNames = @($ExpectedCounts.Keys)
  $duplicated    = @($actualNames | Group-Object | Where-Object { $_.Count -gt 1 } | ForEach-Object { $_.Name })
  $missing       = @($expectedNames | Where-Object { $actualNames -notcontains $_ })
  $unexpected    = @($actualNames | Where-Object { $expectedNames -notcontains $_ } | Select-Object -Unique)
  if ($duplicated.Count -gt 0) { $problems.Add("結果 XML が重複しているクラスがあります: $($duplicated -join ', ')") }
  if ($missing.Count -gt 0) { $problems.Add("結果 XML がないクラスがあります: $($missing -join ', ')") }
  if ($unexpected.Count -gt 0) { $problems.Add("想定外のクラスがあります: $($unexpected -join ', ')") }
  foreach ($r in $rows) {
    if ($ExpectedCounts.ContainsKey($r.Class) -and $r.Total -ne $ExpectedCounts[$r.Class]) { $problems.Add("$($r.Class) の件数が期待($($ExpectedCounts[$r.Class]))と一致しません($($r.Total))") }
  }

  # 5. 実行後の状態(読み取り専用): kanban は、件数・内容・IDENTITY の状態のすべてが実行前と同じであること。
  #    kanban_test は、cards が 0 件のままであること(IDENTITY の進行は許容する。値は記録する)
  $kanbanAfter = Get-DbSnapshot 'kanban'
  $testDbAfter = Get-DbSnapshot 'kanban_test'
  Write-Host "実行後 kanban     : $kanbanAfter"
  Write-Host "実行後 kanban_test: $testDbAfter"
  if ($null -eq $kanbanAfter -or $kanbanAfter -ne $kanbanBefore) { $problems.Add("kanban の件数・内容・IDENTITY の状態が、実行前と同じであることを確認できません") }
  if ($null -eq $testDbAfter -or ($testDbAfter -split '\|')[0] -ne '0') { $problems.Add("kanban_test の cards が 0 件のままであることを確認できません") }

  if ($problems.Count -eq 0) { Write-Host "実行 $Label は、成功と判定した。" }
  else { Write-Host "実行 $Label は、成功とは判定できません:"; $problems | ForEach-Object { Write-Host "  - $_" } }
  return [pscustomobject]@{ Ok = ($problems.Count -eq 0); Rows = $rows }
}
```

**ブロック 2: 実行 A(結果を表示して停止する)**

```powershell
# ---- ブロック 2: 実行 A(card パッケージのテスト。DB 接続先を kanban_test とする環境設定)。ここで停止する ----
# 期待するクラスと件数は、2026-12-23 時点のもの。テストを追加・削除したら、見直す
$resultA = Invoke-TestRun -Label 'A' -TestFilters @('com.example.kanban.card.*') -TestEnv @{ DB_NAME = 'kanban_test'; RUN_EMPTY_DB_TEST = 'true' } -ExpectedCounts @{
  CardApiEmptyDatabaseTest    = 4
  CardApiEmptyListTest        = 14
  CardApiTest                 = 74
  CardCreateControllerTest    = 56
  CardCreateEmptyDatabaseTest = 5
  CardServiceTest             = 106
  CardUpdateServiceTest       = 49
  CardUpdateControllerTest    = 41
  CardUpdateEmptyDatabaseTest = 32
  CardDeleteControllerTest    = 5
  CardDeleteServiceTest       = 2
  CardDeleteEmptyDatabaseTest = 10
}
"---- A の結果(集計)。この表示を、控えとして残してください ----"
$resultA.Rows | Format-Table -AutoSize
"A の判定: Ok = $($resultA.Ok)"
"ここで停止します。A の結果を確認し、記録を残してから、B のコードブロックを(別に)実行してください。A に異常がある場合は、B に進まないでください"
```

**ブロック 3: 実行 B(A の結果を記録したあとに、別に実行する)**

```powershell
# ---- ブロック 3: 実行 B(環境変数なし)。A に異常がなく、A の結果を記録したあとだけ、別に実行する ----
# B の cleanTest は、A の結果 XML を削除する。A の集計の記録を、先に残しておくこと
if ($null -eq $resultA -or -not $resultA.Ok) {
  "A の結果がないか、A に異常があります。B には進みません"
}
else {
  # 期待するクラスと件数は、2026-12-19 時点のもの。テストを追加・削除したら、見直す
  $resultB = Invoke-TestRun -Label 'B' -TestFilters @('com.example.kanban.DatabaseConnectionTest', 'com.example.kanban.KanbanBackendApplicationTests') -TestEnv @{} -ExpectedCounts @{
    DatabaseConnectionTest        = 4
    KanbanBackendApplicationTests = 1
  }
  "---- B の結果(集計) ----"
  $resultB.Rows | Format-Table -AutoSize
  "B の判定: Ok = $($resultB.Ok)"
}
```

**実際に実行した形と、一般向けの手順の区別**
- 2026-12-19 の最終検証では、ラッパーのダウンロードを避けるため、**ローカルにある展開済みの Gradle を直接起動した。**
- 付けたオプションは、`cleanTest test --no-build-cache --no-daemon --offline --console=plain` で、`--tests` は、A が `"com.example.kanban.card.*"`、B が 2 クラスの指定である。A の前には、`CardApiEmptyDatabaseTest` だけを、同じ環境設定で実行した(A0。4 件)。
- 上のコードは、**Gradle Wrapper(`.\gradlew.bat`)を使う一般向けの手順**で、`--no-daemon` と `--offline` は付けていない。
- **2026-12-21 の実行(Issue #15)。README のコードを、そのまま全部実行したわけではない。** 実際に実行したのは、次の形である。
  - **README から抜き出して、そのまま使ったもの:** 「事前確認」の関数 `Test-TestConnectionTarget` と、ブロック 1 の 3 つの関数(`Get-DbSnapshot`、`Get-TestResultRows`、`Invoke-TestRun`)。1 つの `.ps1` ファイルにまとめ、リポジトリのルートから実行した。ブロック 1 の関数は、後述の正規表現の修正を除き、README のコードと同じである。
  - **README のブロック 2・3 とは違う点:** ブロック 2(A)とブロック 3(B)の呼び出しは、README のコードのままではなく、スクリプトに書き直した。A の `-ExpectedCounts` に、新しい 3 クラスを加えた。A と B を、1 回の実行で続けて行い、A が成功した場合だけ B に進む形にした(README は、A の結果を記録して停止し、B を別に実行する形)。A の集計は、B の前に表示された。**このため、ブロック 2・3 は、README のとおりの形(A で停止して、B を別に実行する)では、実行していない。**
  - Gradle Wrapper(`.\gradlew.bat`)を使い、デーモンあり、オンラインで実行した(`--no-daemon` と `--offline` なし)。
  - **結果:** A は 334 件(9 クラス)が成功(失敗 0、エラー 0、スキップ 0)。B は 5 件が成功(失敗 0、エラー 0、スキップ 0)。合計 339 件。実行前後の `Get-DbSnapshot` の比較で、`kanban` の件数、内容、IDENTITY(`332/t`)が同じだった。`kanban_test` は 0 件のままで、IDENTITY は `182/t` から `312/t` に進んだ。
  - **この実行の前に、コードの誤りを 1 件見つけて直した。** `Get-DbSnapshot` の判定の正規表現が `(true|false)` だったが、PostgreSQL は、`format('%s/%s', …)` の boolean を `t` / `f` で出力するため、`332/t` に一致せず、「実行前の状態を取得できません」と表示して、テストを実行せずに止まった(安全側の動作。この時点では、テストは実行されなかった)。正規表現を `(t|f|true|false)` に直した(README と、実行したスクリプトの 2 か所)。
  - 実際に使ったスクリプトは、リポジトリの外の一時フォルダに置いており、リポジトリには含めていない。
- **2026-12-23 の実行(Issue #19)。** 「事前確認」の関数とブロック 1 の関数を README から読み込むスクリプト(リポジトリ外)で、A と B を別々に実行した(ブロック 2・3 を、そのまま貼り付けた実行ではない)。A は 398 件、B は 5 件が成功した(合計 403 件。失敗 0、エラー 0、スキップ 0)。実行の前後で、`kanban` の件数、内容、IDENTITY(334)は同じだった。`kanban_test` は 0 件のままで、IDENTITY は A で 482 から 673 に進み、B では変わらなかった。

#### 通常のテスト(接続先: `kanban`)

> **【旧手順(履歴)。現在は推奨しない】** この手順は、1 回で全件を実行する。`kanban` に接続する `CardApiTest` では、通常、**テストメソッドごとにテスト用のトランザクションが開始され、終了時にロールバック(取り消し)される。** **正常にロールバックされても、IDENTITY の採番に使われるシーケンスの値は、元に戻らない。** そのため、`kanban` の IDENTITY の状態(`last_value`、`is_called`)は進む。件数・内容が変わらないことは、実行の前後で、読み取り専用の SELECT で比べて確認する。下の期待値(成功 71 件、`CardApiEmptyDatabaseTest` の Total 2 / Skipped 2)は、Issue #7(2026-12-03)時点のもので、**現在のテスト(8 クラス)とは合わない**。この手順で全件を実行した場合の現在の件数は、**未測定**である。現在は、上の「推奨する実行手順(2 段階)」を使う。

- **[実行済み]**(2026-12-03。71 件成功、終了コード 0): `backend` フォルダで `.\gradlew.bat test --rerun-tasks --console=plain`

**手順 [この形では未実行]**(上のコマンドに、事前確認と、終了コードと結果 XML による判定を加えた形)

```powershell
if (-not (Get-Command Test-TestConnectionTarget -CommandType Function -ErrorAction SilentlyContinue)) {
  "事前確認の関数 Test-TestConnectionTarget が定義されていません。上の「事前確認」の関数を定義してから、実行してください。テストを実行しません。"
}
else {
  $connectionProblems = @(Test-TestConnectionTarget)
  if ($connectionProblems.Count -gt 0) {
    "意図した接続先(localhost:5432 の kanban)であることを確認できないため、テストを実行しません:"
    $connectionProblems | ForEach-Object { "  - $_" }
  }
  else {
    $expectedPassed = 71          # 2026-12-03 の時点の成功件数。テストを追加・削除したら、更新する
    $gradleExit = $null
    $runStartedAt = Get-Date
    Push-Location backend
    try {
      .\gradlew.bat test --rerun-tasks --console=plain
      $gradleExit = $LASTEXITCODE
    }
    finally { Pop-Location }
    "Gradle の終了コード: $gradleExit"

    # 判定: 次の問題が 1 つでもあれば、成功と判定しない
    $verdictProblems = New-Object System.Collections.Generic.List[string]
    if ($null -eq $gradleExit -or $gradleExit -ne 0) { $verdictProblems.Add("Gradle の終了コードが 0 ではありません($gradleExit)") }
    $resultFiles = @(Get-ChildItem backend\build\test-results\test\TEST-*.xml -ErrorAction SilentlyContinue)
    if ($resultFiles.Count -eq 0) { $verdictProblems.Add("結果の XML がありません") }
    $resultRows = @($resultFiles | ForEach-Object {
      $suite = ([xml](Get-Content $_.FullName -Raw -Encoding UTF8)).testsuite
      [pscustomobject]@{
        Class   = ($suite.name -split '\.')[-1]
        Total   = [int]$suite.tests            # XML の tests 属性。スキップした件数を含む
        Skipped = [int]$suite.skipped
        Failed  = [int]$suite.failures
        Errors  = [int]$suite.errors
        Fresh   = ($_.LastWriteTime -ge $runStartedAt.AddSeconds(-2))     # 今回の実行で作られた XML か
      }
    })
    $resultRows | Format-Table -AutoSize
    # 成功の件数 = Total - Skipped - Failed - Errors
    $passedTotal = ($resultRows | Measure-Object -Property Total -Sum).Sum - ($resultRows | Measure-Object -Property Skipped -Sum).Sum - ($resultRows | Measure-Object -Property Failed -Sum).Sum - ($resultRows | Measure-Object -Property Errors -Sum).Sum
    "成功の件数 : $passedTotal(期待 $expectedPassed)"
    if (@($resultRows | Where-Object { -not $_.Fresh }).Count -gt 0) { $verdictProblems.Add("今回の実行結果であることを確認できない XML があります") }
    if (@($resultRows | Where-Object { $_.Failed -gt 0 -or $_.Errors -gt 0 }).Count -gt 0) { $verdictProblems.Add("失敗またはエラーがあります") }
    if (@($resultRows | Where-Object { $_.Skipped -gt 0 -and $_.Class -ne 'CardApiEmptyDatabaseTest' }).Count -gt 0) { $verdictProblems.Add("想定外のスキップがあります(スキップしてよいのは CardApiEmptyDatabaseTest だけ)") }
    # 通常の実行では、CardApiEmptyDatabaseTest は全件スキップされる(2026-12-03 の時点: Total 2、Skipped 2、Failed 0、Errors 0)
    $emptyDbRows = @($resultRows | Where-Object { $_.Class -eq 'CardApiEmptyDatabaseTest' })
    if ($emptyDbRows.Count -ne 1) { $verdictProblems.Add("CardApiEmptyDatabaseTest の結果 XML がありません(または複数あります)") }
    elseif ($emptyDbRows[0].Total -ne 2 -or $emptyDbRows[0].Skipped -ne 2 -or $emptyDbRows[0].Failed -ne 0 -or $emptyDbRows[0].Errors -ne 0) { $verdictProblems.Add("CardApiEmptyDatabaseTest が想定(Total 2、Skipped 2、Failed 0、Errors 0)と異なります") }
    if ($passedTotal -ne $expectedPassed) { $verdictProblems.Add("成功の件数が期待($expectedPassed)と一致しません") }
    if ($verdictProblems.Count -eq 0) { "成功(終了コード 0、結果 XML も期待どおり)" }
    else { "成功とは判定できません:"; $verdictProblems | ForEach-Object { "  - $_" } }
  }
}
```

- **2026-12-03 時点の記録(件数は、テストを追加すると変わる。詳しい検証記録は [API_DESIGN.md](./API_DESIGN.md) の「8.4」を参照する):** 成功 71 件(`CardServiceTest` 27、`CardApiEmptyListTest` 14、`CardApiTest` 25、`DatabaseConnectionTest` 4、`KanbanBackendApplicationTests` 1)。失敗とエラーは 0 件。スキップは、`CardApiEmptyDatabaseTest` の結果 XML 上 2 件だけ(Total 2、Skipped 2、Failed 0、Errors 0。想定どおり。スキップは成功ではない)。
- **終了コードが 0 でも、結果 XML(件数、スキップ、失敗、エラー)を確認する。** 終了コードが 0 でない場合、XML がない場合、今回の実行結果と確認できない場合は、成功と判定しない。**テストを追加・削除したら、`$expectedPassed` と、`CardApiEmptyDatabaseTest` の想定(Total 2、Skipped 2)を更新する。**
- `kanban` のデータは、テストが追加した行を終了時に取り消す(自動採番の番号は進む)。`DELETE`、`TRUNCATE`、`DROP` は使わない。

#### 空 DB 専用テスト(接続先: `kanban_test`)

- **前提:** `kanban_test` が作成済みで、`cards` が 0 件であること(下の手順でも確認する)。
- **[実行済み]**(2026-12-03。4 件成功、終了コード 0): 環境変数 `DB_NAME=kanban_test` と `RUN_EMPTY_DB_TEST=true` を、そのシェルの中だけで設定し、`backend` フォルダで `.\gradlew.bat test --tests "*CardApiEmptyDatabaseTest" --rerun --console=plain` を実行し、終了コードと結果 XML(Total 4、スキップ 0、失敗 0、エラー 0)を確認し、`finally` で環境変数を元の値に戻した。

**手順 [この形では未実行]**(上の実行を、README 向けにまとめ直した形。事前確認、終了コードと結果の判定、環境変数の復元を含む)

```powershell
if (-not (Get-Command Test-TestConnectionTarget -CommandType Function -ErrorAction SilentlyContinue)) {
  "事前確認の関数 Test-TestConnectionTarget が定義されていません。上の「事前確認」の関数を定義してから、実行してください。テストを実行しません。"
}
else {
  $connectionProblems = @(Test-TestConnectionTarget)
  if ($connectionProblems.Count -gt 0) {
    "意図した接続先(localhost:5432 の kanban-db)であることを確認できないため、テストを実行しません:"
    $connectionProblems | ForEach-Object { "  - $_" }
  }
  else {
    # kanban_test が存在し、cards が 0 件であること(テスト自身も確認するが、先に確認する)
    $emptyCount = docker compose exec -T db psql -U kanban -d kanban_test -v ON_ERROR_STOP=1 -At -c "select count(*) from cards"
    if ($LASTEXITCODE -ne 0 -or $emptyCount -ne '0') {
      "kanban_test の cards が 0 件であることを確認できません(終了コード $LASTEXITCODE、件数 $emptyCount)。テストを実行しません"
    }
    else {
      # 設定前の値を保存する(事前確認で、いずれも未設定と確認済み)
      $savedDbName  = [Environment]::GetEnvironmentVariable('DB_NAME', 'Process')
      $savedRunFlag = [Environment]::GetEnvironmentVariable('RUN_EMPTY_DB_TEST', 'Process')
      $gradleExit = $null
      $runStartedAt = Get-Date
      Push-Location backend
      try {
        $env:DB_NAME = 'kanban_test'            # 接続先のデータベースを kanban_test にする(このシェルの中だけ)
        $env:RUN_EMPTY_DB_TEST = 'true'         # 空 DB 専用テストの実行を許可する
        .\gradlew.bat test --tests "*CardApiEmptyDatabaseTest" --rerun --console=plain
        $gradleExit = $LASTEXITCODE
      }
      finally {
        Pop-Location
        # 成功・失敗にかかわらず、環境変数を元に戻す
        [Environment]::SetEnvironmentVariable('DB_NAME', $savedDbName, 'Process')
        [Environment]::SetEnvironmentVariable('RUN_EMPTY_DB_TEST', $savedRunFlag, 'Process')
      }
      "Gradle の終了コード: $gradleExit"
      "復元後: DB_NAME=" + $(if ($env:DB_NAME) { "設定あり" } else { "未設定" }) + " / RUN_EMPTY_DB_TEST=" + $(if ($env:RUN_EMPTY_DB_TEST) { "設定あり" } else { "未設定" })

      # 判定: 次の問題が 1 つでもあれば、成功と判定しない
      $verdictProblems = New-Object System.Collections.Generic.List[string]
      if ($null -eq $gradleExit -or $gradleExit -ne 0) { $verdictProblems.Add("Gradle の終了コードが 0 ではありません($gradleExit)") }
      $resultFile = Get-Item backend\build\test-results\test\TEST-com.example.kanban.card.CardApiEmptyDatabaseTest.xml -ErrorAction SilentlyContinue
      if ($null -eq $resultFile) { $verdictProblems.Add("結果の XML がありません") }
      else {
        if ($resultFile.LastWriteTime -lt $runStartedAt.AddSeconds(-2)) { $verdictProblems.Add("今回の実行結果であることを確認できない XML です") }
        $suite = ([xml](Get-Content $resultFile.FullName -Raw -Encoding UTF8)).testsuite
        # Total は、XML の tests 属性(スキップした件数を含む)
        "Total $($suite.tests) / スキップ $($suite.skipped) / 失敗 $($suite.failures) / エラー $($suite.errors)"
        if ([int]$suite.tests -ne 4) { $verdictProblems.Add("Total が 4 ではありません($($suite.tests))") }
        if ([int]$suite.skipped -ne 0) { $verdictProblems.Add("スキップがあります($($suite.skipped))。スキップは成功ではありません") }
        if ([int]$suite.failures -ne 0 -or [int]$suite.errors -ne 0) { $verdictProblems.Add("失敗またはエラーがあります") }
      }
      if ($verdictProblems.Count -eq 0) { "成功(4 件すべて成功)" }
      else { "成功とは判定できません:"; $verdictProblems | ForEach-Object { "  - $_" } }
    }
  }
}
```

- **`--tests` で、このクラスだけを指定する。** `DB_NAME=kanban_test` で全テストを実行すると、`DatabaseConnectionTest`(接続先が `kanban` であることを確認する)が失敗する。
- **`--rerun` について:** `DB_NAME` などの環境変数を変えただけでは、Gradle の「最新の状態」の判定に反映されず、テストの実行が省略される場合がある。そのため、`--rerun` を付けて、再実行を指定する。
- **テスト自身の安全確認(3 層)と、その限界:**
  1. `RUN_EMPTY_DB_TEST` が `true` でなければ、スキップする。
  2. `DB_NAME` が `kanban_test` で、実際の接続先のデータベース名(`current_database()`)も `kanban_test` でなければ、**失敗する**(スキップしない)。
  3. `cards` が 0 件でなければ、**失敗する**(データは削除しない)。
  - **これらは、データベースの「名前」と「件数」を確認するもので、接続先の「ホスト」(`DB_HOST`)や「ポート」(`DB_PORT`)までは保証しない。** たとえば、別のサーバーに、同じ名前の空の `kanban_test` があれば、接続できてしまう。そのため、上の**事前確認(`DB_HOST` と `DB_PORT` の未設定、公開ポート 5432 番、`healthy`)を、省略しない。** なお、この事前確認も、接続先を完全に保証するものではない(上の「確認できる範囲と、限界」)。
- **結果の確認:** Total 4(全件取得 1、`listId` の 3 値で 3)、スキップ 0、失敗 0、エラー 0。**スキップや未実行は、成功とみなさない。**
- 実行後に、`DB_NAME` と `RUN_EMPTY_DB_TEST` が、実行前の状態(未設定)に戻っていることを確認する(上のコードが表示する)。
- **データを誤って削除しないための注意:** 0 件の確認は、`kanban_test` だけで行う。**`kanban` のデータを空にして確認しない。** 環境変数を設定したまま、`bootRun` など他のコマンドを実行しない(`kanban_test` に接続してしまう)。`finally` で、必ず戻す。

### API の確認

サーバーを起動した状態で、別のターミナル(PowerShell)から実行する。

```powershell
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8   # 日本語の文字化けを防ぐ
curl.exe -i -H "Accept: application/json" http://127.0.0.1:8080/api/cards     # 一覧取得
curl.exe -i -H "Accept: application/json" http://127.0.0.1:8080/api/cards/8   # 1件取得
curl.exe -i -H "Accept: application/json" "http://127.0.0.1:8080/api/cards?listId=todo"   # 絞り込み(todo 列のカード)
curl.exe -i -H "Accept: application/json" "http://127.0.0.1:8080/api/cards?listId=abc"    # 不正な値(400)
```

- 上の最後の 2 行(`listId`)は **[この形では未実行]**(同じ URL は、2026-12-03 に、別のオプションで `curl.exe` により確認済み)。URL は、`&` や空白(`%20`)を含む場合があるため、二重引用符で囲む。`listId` の仕様(有効な値、400 になる指定、未知のパラメータの無視)は、[API_DESIGN.md](./API_DESIGN.md) の「5.4」を参照する。
- `8` は、2026-12-01 に確認した環境の `id` である。**`id` は環境によって異なるため、一覧取得の結果にある `id` に置き換える。**
- 返る項目、エラー(400・404)と、404 の確認に使う `id` の調べ方は、[API_DESIGN.md](./API_DESIGN.md) を参照する。

## フロントエンド(React + Vite)の開発手順

`frontend/` は、React + Vite + TypeScript + Tailwind CSS で作った、**カードの表示、登録、更新、削除ができる**画面である(Issue #9: 表示、Issue #13: 登録、Issue #15: 詳細モーダルでの編集・完了・列の移動、Issue #17: ドラッグ&ドロップでの移動・並べ替えと、優先度順・期限順の表示ソート。↑ ↓ ボタンは、Issue #17 で廃止した)。削除は、詳細モーダルから行う(Issue #19)。期限切れの強調などは未実装である。現行の `index.html`(localStorage 版)とは別のもので、`index.html` は、これまでどおり、ブラウザで直接開いて使う。

前提: Node.js(v26.14.0 で確認)と npm がインストールされていること。PostgreSQL(Docker)と backend が起動していること(上の「バックエンド」の節)。

```powershell
cd frontend
npm install      # 初回のみ
npm run dev      # 開発用サーバーを起動(http://localhost:5173)
```

- **ポートは固定する(backend: 8080、frontend: 5173)。** 5173 が使用中のときは、別のポートで起動せずに、エラーで終了する(`vite.config.ts` の `strictPort: true`)。その場合は、使用中のプロセスを確認して報告する。8080 が使用中の場合も、別のポートに切り替えず、起動に失敗したことを報告する。競合時の動作は、2026-12-07 に、対象のポートを確認用のダミーで使用中にして、実際に確認した。**5173:** `npm run dev` と Vite 本体の直接実行は、どちらも「Port 5173 is already in use」を表示し、終了コード 1 で終了した。別のポートの起動 URL は出なかった。**8080:** `backend` で `.\gradlew.bat bootRun --no-daemon --args='--server.address=127.0.0.1'` を実行すると、「Port 8080 was already in use」を表示し、backend 本体と Gradle は、どちらも終了コード 1 で終了した。別のポートでは起動しなかった。DB は起動せずに実行し、DB の接続エラーが先に出ることはなかった。確認後、起動したプロセスは残らず、5173〜5175、8080〜8082、5432 は未使用だった。
- **API の呼び出し:** ブラウザは `/api/cards` を 5173 番に送り、Vite のプロキシが `http://127.0.0.1:8080` に転送する。backend の CORS の設定は不要である。
- **起動・停止のルール**は、[CLAUDE.md](./CLAUDE.md) の「サーバーの起動・停止」を参照する。確認が終わったら、起動したサーバーを停止する(起動したターミナルで `Ctrl+C`)。
- **検査:** `frontend` で、次を実行する。コマンドの終了コードが 0 であることを確認する。リンターは、ESLint ではなく oxlint である。

```powershell
npx tsc -b        # 型チェック
npm run build     # ビルド(生成される dist/ は、Git の管理対象外)
npm run lint      # oxlint
```

- **検査の結果(2026-12-06):** 型チェック(`tsc -b`)、`npm run build`、`npm run lint` は、いずれも終了コード 0 だった。lint は、`src` の TS・TSX 7 ファイルを明示して実行し、診断 0 件だった。
- **検査の結果(2026-12-19。Issue #13 の最終検証。ローカルの実行ファイルを直接実行し、`npx` と `npm run` は使っていない):**
  - 型チェック(`tsc -b`。TypeScript 7.0.2)を実行し、終了コード 0(出力なし)を確認したあとで、ビルド(`vite build`。Vite 8.4.1)を実行した。ビルドは終了コード 0 だった(`built in 262ms`、22 モジュール)。
  - lint(oxlint 1.96.0)は、終了コード 0 で、エラー 0、警告 1 件(`src/App.tsx:68:5`、`react(set-state-in-effect)`)だった。**修正も抑制もしていない。**今後の改善候補である。
- **検査の結果(2026-12-23。Issue #19):** 型チェック(`npx tsc -b`)、`npm run lint`、`npm run build` は、いずれも終了コード 0 だった(ビルドは 24 モジュール)。lint の警告は、既知の 1 件(`src/App.tsx:68:5`)だけである。
- **frontend の自動テスト環境(2026-12-18 時点で確認した範囲):** `package.json` に `test` スクリプトはなく、vitest、jest、testing-library の記載もない。Git の追跡対象の `frontend/` 配下(`git ls-files frontend`)に、`test`・`spec`・`vitest` を名前に含むファイルもない。そのため、frontend は、型チェック・lint・ビルド・ブラウザでの目視確認で確認する。**これは 2026-12-18 時点の確認結果であり、実装前に確認した記録ではない。**
- **表示の確認(2026-12-05。ブラウザで目視):** 8 件(サンプル 5 件 + 試験データ 3 件)の 3 列への表示、並び順、期限あり・なし、日本語、読み込み中、通信失敗とその復帰、0 件の表示。0 件と通信失敗は、ブラウザの開発者ツール(Overrides と通信のブロック)で確認した。DB のデータは変更していない。
- **backend を停止した状態(2026-12-06。ブラウザで目視):** Vite のプロキシが HTTP 502 を返し、画面に「サーバーがエラーを返しました(HTTP 502)。」が赤い枠で表示される。画面は白くならない。
- **未確認:** HTTP 500 の表示。`AbortSignal` による通信の中止の厳密な検証(Network タブで、1回目が `canceled`、2回目が 200 になることは目視で確認した)。**400 の拒否の表示(S1)と 500 などの表示(S4)の画面確認**(2026-12-18 時点。Chrome の Self-XSS 保護を無効にせず、疑似応答の差し込みを行っていない。S2 は省略)。
- 詳細は、[SCREEN_DESIGN.md](./SCREEN_DESIGN.md) の S1-R と、[API_DESIGN.md](./API_DESIGN.md) の「8.6」(表示の確認)と、「9.10」・「9.12」(登録の確認)を参照する。
