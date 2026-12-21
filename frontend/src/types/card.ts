// GET /api/cards のレスポンスに対応する型(API_DESIGN.md の「4. カードの項目」)

/** 列の ID。DB の cards.list_id と同じ値 */
export type ListId = 'todo' | 'doing' | 'done'

/** カード1件 */
export interface Card {
  id: number
  title: string
  listId: ListId
  /** 期限(YYYY-MM-DD)。期限なしは null */
  dueDate: string | null
  /** 同じ列の中の表示順(小さいほど上) */
  position: number
  /** ISO 8601 形式の UTC */
  createdAt: string
  updatedAt: string
}

/**
 * POST /api/cards のリクエスト本文(API_DESIGN.md の「9.2」)。
 * id、position、日時は、サーバーが決めるため含めない。
 * title の前後の空白の除去と、入力の最終的な検証は、backend が行う。
 */
export interface CreateCardRequest {
  title: string
  listId: ListId
  /** 期限(YYYY-MM-DD)。期限なしは null */
  dueDate: string | null
}

/**
 * 登録後の一覧の再取得の結果。
 * 'ok': 画面に反映された(または、より新しい取得が反映済み)。'failed': 再取得に失敗した。
 * 'aborted': 画面が閉じられたため中止された。
 */
export type ReloadResult = 'ok' | 'failed' | 'aborted'

/** 画面に表示する列の定義。配列の順が、左から右への表示順 */
export const LISTS: readonly { id: ListId; label: string }[] = [
  { id: 'todo', label: 'ToDo' },
  { id: 'doing', label: '進行中' },
  { id: 'done', label: '完了' },
]
