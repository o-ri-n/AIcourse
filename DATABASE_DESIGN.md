# タスク管理ボード データ保存方式・データ構造

本書は、[REQUIREMENTS.md](./REQUIREMENTS.md)(要件定義書本体)から分割した、データに関する設計である。

## 1. 現状のデータ保存方式

**現行アプリ(`index.html` / `script.js`)は、データベースを使用していない。** サーバーも使わない([REQUIREMENTS.md](./REQUIREMENTS.md) の「3. 制約事項」)。データは、利用者のブラウザの localStorage にだけ保存する(キー名 `kanban-cards`。詳細は「3.1 保存データ(CARD)」)。

本書の「2. ER図」「3. データ定義」は、**現行アプリ(localStorage 版)が持つデータの構造を説明するもの**である。

これとは別に、将来の移行([TECH_STACK.md](./TECH_STACK.md) 第2部)に向けて、PostgreSQL に `cards` テーブルを作成した。**このテーブルは、現行アプリとは連携していない**(現行アプリは localStorage だけを使う)。PostgreSQL の設計は「4. PostgreSQL テーブル設計(cards)」に記載する。

### 実装の状況(2026-12-01 の作業時点)

| 項目 | 状況 |
|---|---|
| 現行アプリ(localStorage 版) | 変更なし。引き続き localStorage だけを使う |
| PostgreSQL の環境(Docker)、データベース `kanban` | 作成済み |
| `cards` テーブル・制約・インデックスの作成(`db/schema.sql`) | 作成済み |
| SQL の基本操作(INSERT / SELECT / WHERE / DELETE)の確認 | 確認済み(2026-11-24。確認用のデータは削除済み) |
| Spring Boot からの `cards` テーブルの参照 | 確認済み(`DatabaseConnectionTest` の4件が成功) |
| `cards` テーブルのデータ件数 | 8件(2026-12-05 の作業時点の状態。今後の操作で変わる。2026-12-21 時点は「4.8」)。内訳は、`db/seed.sql` のサンプル 5 件と、React 版の表示確認のために SQL で追加した試験データ 3 件(id 156、157、158。タイトルは「確認用: 〜」)。試験データは、削除せずに残している |
| REST API | 読み取り(一覧取得、`listId` による列の絞り込み、1件取得)と、登録(`POST /api/cards`。Issue #13)に加え、更新(`PUT /api/cards/{id}`)と並べ替え(`PUT /api/cards/{id}/position`。Issue #15)が実装済み([API_DESIGN.md](./API_DESIGN.md))。削除(`DELETE /api/cards/{id}`。Issue #19)も実装済み |
| フロントエンドとバックエンド(PostgreSQL)の連携 | **読み取り、登録、更新、並べ替えが、React 版(`frontend/`)で連携済み**(Issue #9: API 経由で表示。Issue #13: 各列の登録フォームから登録。Issue #15: 詳細画面での編集・状態変更。Issue #17: ドラッグ&ドロップでの移動・並べ替え。↑ ↓ ボタンは廃止した)。**現行アプリ(`index.html`、localStorage 版)は、連携していない**。React 版の削除も連携済み(Issue #19) |
| サンプルデータの登録(`db/seed.sql`) | 実施済み(「4.6」) |
| localStorage のデータの移行 | 未実施 |

---

## 2. ER図(データ構造)【現行: localStorage】

ER図とは、データの種類と、それらの関係を示す図である。この図は、**現行アプリ(localStorage 版)が持つデータの構造を説明するためのもの**である。PostgreSQL の設計は「4. PostgreSQL テーブル設計(cards)」を参照する。

- **CARD(カード)**: 利用者が登録する情報。ブラウザの localStorage に保存される。
- **LIST(列)**: プログラム内に書かれた**固定値**(ToDo・進行中・完了の3つ)。利用者が追加・変更・削除できず、**保存の対象ではない**。

```mermaid
erDiagram
    LIST ||--o{ CARD : "含む"

    LIST {
        string id PK "固定値: todo, doing, done"
        string name "固定値: ToDo, 進行中, 完了"
        int order "固定値: 表示順(左から1, 2, 3)"
    }

    CARD {
        string id PK "他のカードと重ならない文字列"
        string title "カードのタイトル"
        string list FK "所属する列のid"
        string dueDate "期限(YYYY-MM-DD)。期限なしの場合はnull"
    }
```

| 関係 | 内容 |
|---|---|
| LIST と CARD | 1つの列は、0枚以上のカードを含む。1枚のカードは、必ず1つの列に所属する |

`LIST` の `name` と `order` は、画面の見出しと表示順を決めるための固定値であり、保存データには含まれない。保存データの中でカードが持つのは、所属する列の `id`(`list` 項目)だけである。

図の「PK」は、他と区別するための項目、「FK」は、別のデータとの関連を示す項目である。

## 3. データ定義【現行: localStorage】

### 3.1 保存データ(CARD)

保存先は、ブラウザの localStorage である。

| 項目 | 内容 |
|---|---|
| 保存のキー名 | `kanban-cards` |
| 保存の形式 | すべてのカードを一覧にして、JSONという文字データの形式で保存する |
| 保存のタイミング | 追加・編集・削除・移動・並べ替え・期限の変更のたび。ただし、ドラッグ&ドロップで元と同じ位置に離した場合は保存しない。アプリを開いたときにも1回保存する |
| カードの並び順 | カードは、内部で1本の並び順(初期は追加した順)で管理される。各列の中の表示順は、この並び順で決まる。ドラッグ&ドロップで移した(並べ替えた)カードは、離した位置の前後のカードの間に入る。列の末尾へ離した場合は、その列の最後に表示される。並び順を表す専用の項目(`order` など)は設けない。保存されるカードの一覧の並びが、そのまま並び順になる。矢印ボタンで移したカードは、並び順を変えず、所属する列だけが変わる |

| 項目名 | 意味 | 型 | 必須 | 値・制約 |
|---|---|---|---|---|
| `id` | カードの識別用の文字 | 文字列 | 必須 | 他のカードと重ならない文字列。アプリが自動で作る(利用者は入力しない) |
| `title` | カードのタイトル | 文字列 | 必須 | 前後の空白を取り除いた文字。画面からの入力では、空にできない。文字数の上限は、実装にはない(**要確認**: 上限を設けるか) |
| `list` | 所属する列 | 文字列 | 必須 | `todo` / `doing` / `done` のいずれか |
| `dueDate` | 期限 | 文字列 または null | 必須(値は null 可) | `YYYY-MM-DD` 形式(例: `2026-11-20`)。期限なしは `null`。過去の日付も指定できる |

「null」は、値がない状態を表す。

その他、実装に上限はないが、仕様として決めていない事項は次のとおり。

| 事項 | 現在の動作 | 状況 |
|---|---|---|
| 1つの列に置けるカード数 | 上限なし | **要確認** |
| 同じタイトルのカード | 複数登録できる | **要確認**(許可してよいか) |
| 保存できるカード数・容量 | ブラウザの localStorage の容量に依存する | **要確認** |

### 3.2 固定値(LIST)

プログラム内に書かれた値であり、保存されない。

| id | 名称 | 表示順(左から) |
|---|---|---|
| `todo` | ToDo | 1 |
| `doing` | 進行中 | 2 |
| `done` | 完了 | 3 |

### 3.3 読み込みと保存のルール

| 場面 | 動作 |
|---|---|
| 保存データがない(初回) | サンプルカードを表示し、そのまま保存する |
| 保存データがある | 保存されたカードを、保存された並び順のまま表示する。カードが0枚(空の一覧)の場合も、空のまま表示する |
| 保存データが壊れている(JSONとして読めない、カードの一覧の形になっていない) | 初回と同じ状態(サンプルカード)から始め、保存し直す。壊れていたデータは失われる |
| 一部のカードの形が正しくない(`id` / `title` が文字列でない、`list` が3つの列のいずれでもない) | 正しいカードだけを読み込む。正しくないカードは、次の保存で失われる |
| `dueDate` がない、または `YYYY-MM-DD` の形でない | 期限なし(`null`)として読み込む。期限が導入される前の保存データも、この扱いで読み込める |
| 保存に失敗した(容量不足・保存禁止など) | アプリは動き続ける。保存はされず、画面には通知されない(ブラウザのコンソールにエラーが出る) |

### 3.4 サンプルデータ(初回に表示するカード)

| タイトル | 列 | 期限 |
|---|---|---|
| サンプル: レポートを書く | ToDo | なし |
| サンプル: 買い物に行く | ToDo | なし |
| サンプル: 課題を進める | 進行中 | なし |
| サンプル: 要件定義を作る | 完了 | なし |

### 3.5 保存データの例

```json
[
  { "id": "m3k9x2a1b2c3d4", "title": "レポートを書く", "list": "todo", "dueDate": "2026-11-20" },
  { "id": "m3k9x2a5e6f7g8", "title": "買い物に行く", "list": "doing", "dueDate": null }
]
```

---

## 4. PostgreSQL テーブル設計(cards)【作成済み・現行アプリとは未連携・React 版が読み取り・登録・更新・並べ替え・削除で連携】

本章は、PostgreSQL に作成した `cards` テーブルの設計である。現行アプリ(「2.」「3.」。`index.html`、localStorage 版)は、このテーブルを使っていない。読み取りの REST API(一覧取得、`listId` による列の絞り込み、1件取得)と、登録の REST API(`POST /api/cards`)は実装済みである([API_DESIGN.md](./API_DESIGN.md))。React 版(`frontend/`)は、その API でカードを取得して表示し、各列の登録フォームからカードを登録する([SCREEN_DESIGN.md](./SCREEN_DESIGN.md) の S1-R)。削除の API(`DELETE /api/cards/{id}`)と、React 版の詳細モーダルからの削除も実装済みである(Issue #19)。**Issue #15 で、更新の API(`PUT /api/cards/{id}`、`PUT /api/cards/{id}/position`)と React 版の詳細画面を追加した(実装済み。削除は対象外)。それに伴い、`description` と `priority` の2カラムを追加した(「4.7」。適用済み)。**

テーブルは `cards` の1つだけである。列(todo / doing / done)は固定値のため、テーブルにはせず、`list_id` の CHECK 制約で表す。作成の SQL は [db/schema.sql](./db/schema.sql) にある(実行は手動。既にテーブルがある状態で再実行するとエラーになる)。

### 4.1 カラム定義

| カラム | 型 | NULL | 初期値 | 制約・意味 |
|---|---|---|---|---|
| `id` | BIGINT | 不可 | 自動採番(`GENERATED ALWAYS AS IDENTITY`) | 主キー。カードの識別用の数値 |
| `title` | TEXT | 不可 | なし | 空・空白だけは不可(`btrim(title) <> ''`)。文字数の上限は設けない(上限は**要確認**) |
| `list_id` | VARCHAR(10) | 不可 | なし | `todo` / `doing` / `done` のいずれか(CHECK) |
| `due_date` | DATE | 可 | なし(NULL) | 期限(日付のみ)。NULL は期限なし。過去の日付も入れられる |
| `position` | INTEGER | 不可 | なし | 同じ列の中での表示順(0以上。小さいほど上)。「4.3」参照 |
| `description` | TEXT | 不可 | 空文字 `''` | 詳細内容。空文字は「詳細なし」(NULL は使わない)。文字数の上限は設けない。**Issue #15 で追加** |
| `priority` | VARCHAR(10) | 不可 | `'medium'` | 優先度。`low`(低)/ `medium`(中)/ `high`(高)のいずれか(CHECK)。**Issue #15 で追加** |
| `created_at` | TIMESTAMPTZ | 不可 | `now()` | 登録した日時 |
| `updated_at` | TIMESTAMPTZ | 不可 | `now()` | 登録時に初期値が設定される。**データベースは、更新時に自動では更新しない。更新 API が更新時に設定する**(「4.4」参照) |

- インデックス: 主キー `cards_pkey`(`id`)、`idx_cards_list_position`(`list_id`, `position`)。`(list_id, position)` に UNIQUE は付けていない。
- CHECK 制約: `title` が空でない、`list_id` が3値のいずれか、`position` が0以上、`priority` が3値のいずれか(Issue #15 で追加)。

### 4.2 現行アプリ(localStorage)との対応

| 現行(localStorage) | PostgreSQL(cards) | 違い |
|---|---|---|
| `id`(文字列) | `id`(数値、自動採番) | 型が異なる。localStorage の ID は引き継がない前提(移行は未定) |
| `title` | `title` | 同じ |
| `list` | `list_id` | 名前が異なる。値は同じ |
| `dueDate`(`YYYY-MM-DD` または null) | `due_date`(DATE または NULL) | 名前と型が異なる |
| 並び順は、全カードの1本の配列の順 | 列ごとの `position`(0始まりの連番) | 管理方法が異なる |
| なし | `description`、`priority` | React 版の更新機能(Issue #15)で追加。現行アプリにはない |
| なし | `created_at`、`updated_at` | 補助項目。現行の機能にはない |

- 期限切れは**保存しない**。現行と同じ条件(期限あり、かつ「完了」列以外、かつ今日より前)で、表示のたびに判定する。
- 矢印移動の移動先での表示位置は、現行の要件どおり**定めない**(末尾に固定する仕様変更は行わない)。React 版の並べ替えと列間の移動は、ドラッグ&ドロップで好きな位置へ動かす方式とする(Issue #17。↑ ↓ ボタンは、Issue #15 で実装し、Issue #17 で廃止した)。詳細モーダルでステータス(列)を変更したカードは、移動先の列の末尾に置く([API_DESIGN.md](./API_DESIGN.md) の「10」。Issue #15)。

### 4.3 `position` の管理(登録時の採番、更新・並べ替え・削除時の振り直しは実装済み)

- `position` は、列ごとに 0, 1, 2…と欠番のない連番にする想定である。**登録(`POST /api/cards`)では、その列の `position` の最大値 + 1(空の列は 0)とし、既存のカードの `position` は変更しない(詰め直さない。[API_DESIGN.md](./API_DESIGN.md) の「9.7」)。** 既存のデータに欠番や重複があっても、最大値 + 1 とする。
- **連番を保つこと、および同じ列で `position` が重複しないことは、データベースでは保証していない**(UNIQUE 制約がないため)。今後のバックエンド(Spring Boot)の実装で、追加・移動・削除のたびに詰め直すなど、アプリ側で管理する。
- 登録時の採番は、上のとおり実装済みである。並べ替えと列の移動は、次の項目のとおり実装済みである。削除(`DELETE /api/cards/{id}`。Issue #19)は、行を物理削除し、同じ列の `position` を 0 からの連番に詰め直す。1つのトランザクションで行い、詰め直すカードの `updated_at` は変えない(途中で失敗した場合の取り消しは未確認。テーブル定義は変更していない)。**同じ列に、ほぼ同時に登録すると、`position` が重複する可能性がある**(排他制御はしない。[API_DESIGN.md](./API_DESIGN.md) の「9.9」。表示順は `position`、`id` の順で固定される)。
- **更新 API(Issue #15。実装済み)は、`position` を次のように変更する([API_DESIGN.md](./API_DESIGN.md) の「10.4」)。** 並び替え(`PUT /api/cards/{id}/position`)では、その列のカードを `position`、`id` の順に並べ、動かすカードを指定の位置に入れて、`position` を 0 から連番に振り直す。列の変更(`PUT /api/cards/{id}`)では、移動先の列の `position` の最大値 + 1(空の列は 0)にし、移動元の列を 0 から連番に振り直す。**いずれも1つのトランザクションの中で行う。** `PUT .../position` に `listId` を指定した列間の移動(Issue #17)は、移動先の列に指定の位置で入れて、移動元と移動先の両方を 0 から連番に振り直す(1 つのトランザクション。動かしたカードの `updated_at` だけを更新する。[API_DESIGN.md](./API_DESIGN.md) の「10.3」「10.4」。途中失敗時のロールバックの実動作は、未確認)。
- 読み取り API は `position` を変更しない。取得時の並び順は [API_DESIGN.md](./API_DESIGN.md) の「5.1」を参照する。

### 4.4 `updated_at` の扱い

- 行を登録したとき、`created_at` と `updated_at` には、そのときの時刻が初期値として入る。
- 行を更新(UPDATE)しても、`updated_at` は**データベースでは自動では変わらない**(トリガーなどの自動更新の仕組みは設けていない)。
- **更新 API(Issue #15。実装済み)は、カードを更新するたびに、UPDATE 文の中で `updated_at = now()` を設定する**(`PUT /api/cards/{id}` と `PUT /api/cards/{id}/position` で動かしたカード。位置の振り直しだけで `position` が変わるほかのカードの `updated_at` は変えない)。

### 4.5 ER図(PostgreSQL)

```mermaid
erDiagram
    CARDS {
        bigint id PK "自動採番"
        text title "空・空白のみ不可"
        varchar list_id "todo / doing / done (CHECK)"
        date due_date "期限。NULL=期限なし"
        int position "同じ列の中の表示順(0始まり)"
        text description "詳細内容。空文字=なし(Issue #15)"
        varchar priority "low / medium / high (CHECK)(Issue #15)"
        timestamptz created_at "登録日時"
        timestamptz updated_at "登録時の日時(DB は自動更新しない。更新 API が設定)"
    }
```

### 4.6 データの状況

`cards` テーブルのデータは、**2026-12-01 の作業時点で5件**である。[db/seed.sql](./db/seed.sql) で投入したサンプルデータで、**今後の学習(登録・更新・削除の実装や画面との連携の確認)に活用するため、削除せずに残す。** これは、その時点の状態の記録であり、今後の操作で変わる。

| `id` | `title` | `list_id` | `position` | `due_date`(投入日との差) |
|---|---|---|---|---|
| 8 | サンプル: レポートを書く | `todo` | 0 | 2026-12-08(7日後) |
| 6 | サンプル: 買い物に行く | `todo` | 1 | NULL |
| 9 | サンプル: 課題を進める | `doing` | 0 | 2026-11-24(7日前) |
| 7 | サンプル: 参考書を読む | `doing` | 1 | NULL |
| 5 | サンプル: 要件定義を作る | `done` | 0 | 2026-11-17(14日前) |

- 5件の `created_at` と `updated_at` は、すべて `2026-12-01 07:33:50.02579+00`(UTC)である。
- 期限は投入日を基準に決めた固定の日付で、自動では変わらない。2026-12-08 を過ぎると、期限を設定している3件(`id` 8、9、5)の期限は、すべて過去の日付になる。期限なしの2件(`id` 6、7)は NULL のままである。
- `id` の値は環境によって異なる。自動テストで追加して取り消した行の分も自動採番が進むため、番号は連続しない。

### 4.7 `description` と `priority` の追加(Issue #15。`kanban` と `kanban_test` に適用済み。2026-12-21)

- 変更は、**2カラムの追加だけ**である(既存のカラム・制約・インデックスは変更しない)。新規に作る環境は [db/schema.sql](./db/schema.sql) を使う。**既に `cards` テーブルがある環境(`kanban`、テスト専用の `kanban_test`)には、`schema.sql` ではなく、次の `ALTER TABLE` を手動で実行する。**
- **実行の前に、既存データを復元できるバックアップを取得する**(例: `pg_dump` で `kanban` を SQL ファイルに出力する。ファイルは、秘密情報を含まないが、リポジトリにはコミットしない)。今回は、2026-12-21 に、リポジトリの外のフォルダに、ボリューム全体の tar と、`kanban`・`kanban_test` それぞれの `pg_dump` を取得してから適用した(復元の試験は未実施)。結果は「4.8」に記載する。

```sql
ALTER TABLE cards
  ADD COLUMN description TEXT        NOT NULL DEFAULT '',
  ADD COLUMN priority    VARCHAR(10) NOT NULL DEFAULT 'medium'
      CHECK (priority IN ('low', 'medium', 'high'));
```

- 既存の行は、`description` が `''`、`priority` が `'medium'` になる。それ以外の値は変わらない(`updated_at` も変わらない)。
- 登録 API(`POST /api/cards`)は変更せず、新しいカードは、この初期値で登録される。

### 4.8 データの状況(2026-12-21。Issue #15 の作業後)

この節は、**その時点の状態の記録**であり、今後の操作で変わる。「4.6」(2026-12-01 の 5 件)と、冒頭の表(2026-12-05 の 8 件)は、当時の記録として残している。

| 項目 | `kanban`(通常のデータベース) | `kanban_test`(テスト専用) |
|---|---|---|
| 行数 | 32 件(todo 19、doing 6、done 7) | 0 件 |
| 内容のハッシュ | `1f76c145f39eaa3c8f8b1178639d36a0`(7 カラム。下の計算式) | `897316929176464ebc9ad085f31e7284`(0 件) |
| IDENTITY(`id` の採番の最終値 / 使用済み) | 334 / `t` | 312 / `t` |

- ハッシュの計算式: `md5(count::text || E'\n' || string_agg(to_json(t)::text, E'\n' ORDER BY id))`(UTC。`id`、`title`、`list_id`、`due_date`、`position`、`created_at`、`updated_at` の 7 カラム)。`description` と `priority` は含めていない(Issue #15 より前の基準値と比べるため)。
- **既存の 30 件は、バックアップ(ALTER 実行前の `pg_dump`)と比べて、7 カラムすべてで差異がない**(`position` を含む。列ごとの並び順も同じ)。30 件の `description` はすべて `''`、`priority` はすべて `'medium'` である。
- ブラウザでの動作確認で、2 件を追加した。
  - `id` 333: タイトル `確認用A(更新)`、`description` は `詳細テスト　日本語`(**全角スペースを含む**。仕様どおりに保存される)、期限 2026-12-25、`priority` は `high`、`list_id` は `done`(列は todo、doing、done と移動した)、`position` は 6、`updated_at` は `created_at` より後である。
  - `id` 334: タイトル `確認`、`description` は `''`、期限なし、`priority` は `medium`、`list_id` は `todo`、`position` は 18。
  - どの列も、`position` は 0 から欠番のない連番である。この 2 件は、削除せずに残している。
- バックアップは、リポジトリ外のバックアップフォルダ(作業した PC のローカルフォルダ。2026-12-21 の日付付き)にある(ボリューム全体の tar、`kanban` と `kanban_test` の `pg_dump`)。**バックアップからの復元は、試験していない(未実施)。** 秘密情報は含まないが、リポジトリにはコミットしない。
- PostgreSQL のポート(5432)は、`127.0.0.1` にだけ公開している(`docker-compose.yml`。他の機器からの接続は、試験していない)。
- **2026-12-22 の現在値(Issue #17 の作業後。上の表は、2026-12-21 の記録として残す)**: `kanban` は 32 件(todo 19、doing 6、done 7)、内容のハッシュ(上の 7 カラムの式。`description` と `priority` は含まない)は `7fd9f77938fc96d43231253db0cc9166`、IDENTITY は 334 / `t`。`kanban_test` は 0 件、ハッシュは `897316929176464ebc9ad085f31e7284`、IDENTITY は 482 / `t`(テストで進む。許容している)。**ハッシュが上の表の値(`1f76c145…`)と違うのは、ブラウザの確認で、確認用の 2 件(ID 333、334)を操作し、`updated_at` などが変わったため**である。この 2 件を除く既存の 30 件は、この 7 カラムが変わっていない。スキーマは、Issue #17 で変更していない。詳細は [API_DESIGN.md](./API_DESIGN.md) の「10.9」を参照する。
