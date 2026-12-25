---
name: quality-check
description: このリポジトリの品質チェック(frontend の lint・build、backend のテスト)をまとめて実行し、問題箇所を報告する。「品質チェック」「テストと lint を実行して」と頼まれたとき、またはコミットや Pull Request の前の確認で使う。
---

# 品質チェック

`scripts/quality-check.ps1` を実行し、結果を報告する。開発ルールは `CLAUDE.md` に従う。

## 手順

1. **対象を決める。** 指定がなければ `all`。
   - `frontend/` だけの変更: `frontend`
   - `backend/`、`db/`、`docker-compose.yml` の変更: `all` または `backend`
2. **backend を含む場合は、DB の状態を確認する**(読み取りだけ)。
   `docker inspect kanban-db --format '{{.State.Status}}/{{.State.Health.Status}}'`
   - 起動と停止の対象は、このプロジェクトの DB コンテナ(サービス名 `db`、コンテナ名 `kanban-db`)だけである。他のコンテナやサーバーは操作しない。
   - `running/healthy` でない場合は、起動してよいかをユーザーに確認する。承認なしで起動しない。
     承認されたら `docker compose up -d --wait db` を実行する。承認されなければ、そのまま次へ進む(backend は「未実行」になる)。
3. **リポジトリのルートで実行する。** `-Target` の値は、**手順 1 で選んだ対象(`all` / `frontend` / `backend`)に置き換える。**
   backend を含む場合は時間がかかるため、タイムアウトを 10 分にする。

   | 手順 1 で選んだ対象 | 実行するコマンド |
   |---|---|
   | `all` | `powershell -NoProfile -ExecutionPolicy RemoteSigned -File scripts\quality-check.ps1 -Target all` |
   | `frontend` | `powershell -NoProfile -ExecutionPolicy RemoteSigned -File scripts\quality-check.ps1 -Target frontend` |
   | `backend` | `powershell -NoProfile -ExecutionPolicy RemoteSigned -File scripts\quality-check.ps1 -Target backend` |

4. **結果を読む。** 出力の最後に表示される「ログ」のフォルダの `summary.txt` を読む。
   失敗がある場合は、同じフォルダの `lint.log`、`build.log`、`backend-A.log`、`backend-B.log`、`backend-*-xml/` を調べ、
   該当するソースを開いて原因を確認する。
5. **報告する。** 次を簡潔に伝える。
   - 項目ごとの「成功・失敗・未実行」と件数
   - 問題箇所(ファイルと行、失敗したテスト名とメッセージ)と、考えられる原因
   - 未実行の項目と、その理由
6. **後片付け。** この手順で DB コンテナを起動した場合は、停止してよいかを確認し、承認されたら `docker compose stop db` を実行する。
   自分が起動していない DB コンテナは停止しない。

## 守ること

- 失敗しても、コードやテストを自動で直さない。修正はユーザーの指示を受けてから行う。
- 「未実行」を成功として扱わない。
- 安全確認で止まった場合は、理由をそのまま報告する。環境変数の解除、確認処理の書き換え、
  `gradlew test` の直接実行などで回避しない。
- `docker compose down -v`、`DROP`、`TRUNCATE`、`DELETE` などで DB のデータを消さない。
- `npm install` が必要と表示された場合は、実行してよいかを確認する。

## 注意

- backend のテストを実行すると、`kanban_test` の IDENTITY の番号が進む(許容している)。`kanban` は変化しないことを、スクリプトが前後で確認する。
- クラスごとの期待件数は照合しない。表示された実行件数が前回より減っていないかを確認し、減っていれば報告する。
