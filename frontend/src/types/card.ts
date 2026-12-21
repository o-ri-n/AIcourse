// GET /api/cards のレスポンスに対応する型(API_DESIGN.md の「4. カードの項目」)

/** 列の ID。DB の cards.list_id と同じ値 */
export type ListId = 'todo' | 'doing' | 'done'

/** 優先度。DB の cards.priority と同じ値 */
export type Priority = 'low' | 'medium' | 'high'

/** カード1件 */
export interface Card {
  id: number
  title: string
  listId: ListId
  /** 期限(YYYY-MM-DD)。期限なしは null */
  dueDate: string | null
  /** 同じ列の中の表示順(小さいほど上) */
  position: number
  /** 詳細内容。詳細なしは空文字 */
  description: string
  priority: Priority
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
 * PUT /api/cards/{id} のリクエスト本文(API_DESIGN.md の「10.2」)。5項目をすべて送る(置き換え)。
 * position は、この API では変更できないため含めない。
 */
export interface UpdateCardRequest {
  title: string
  description: string
  /** 期限(YYYY-MM-DD)。期限なしは null */
  dueDate: string | null
  priority: Priority
  listId: ListId
}

/**
 * 登録・更新・並べ替え後の一覧の再取得の結果。
 * 'ok': 画面に反映された(または、より新しい取得が反映済み)。'failed': 再取得に失敗した。
 * 'aborted': 画面が閉じられたため中止された。
 */
export type ReloadResult = 'ok' | 'failed' | 'aborted'

/** 優先度の選択肢。配列の順が、選択欄の表示順 */
export const PRIORITIES: readonly { id: Priority; label: string }[] = [
  { id: 'low', label: '低' },
  { id: 'medium', label: '中' },
  { id: 'high', label: '高' },
]

/** 画面に表示する列の定義。配列の順が、左から右への表示順 */
export const LISTS: readonly { id: ListId; label: string }[] = [
  { id: 'todo', label: 'ToDo' },
  { id: 'doing', label: '進行中' },
  { id: 'done', label: '完了' },
]
