import type { Card, CreateCardRequest, ListId, UpdateCardRequest } from '../types/card'

/** 成功として扱わない HTTP 応答を表すエラー(GET は 2xx 以外、POST は 201 以外) */
export class HttpError extends Error {
  readonly status: number

  constructor(status: number) {
    super(`HTTP ${status}`)
    this.name = 'HttpError'
    this.status = status
  }
}

/**
 * GET /api/cards: すべてのカードを取得する。
 * API が列の順 → position → id の順に並べて返す(API_DESIGN.md の「5.1」)。
 * 200 以外は HttpError、通信失敗は fetch の TypeError がそのまま投げられる。
 */
export async function fetchCards(signal?: AbortSignal): Promise<Card[]> {
  const response = await fetch('/api/cards', { signal })
  if (!response.ok) {
    throw new HttpError(response.status)
  }
  return (await response.json()) as Card[]
}

/** 201 を受信したが、本文を JSON として読めなかった。登録は済んでいる */
export class CreatedButUnreadableError extends Error {
  constructor() {
    super('201 を受信したが、本文を読めなかった')
    this.name = 'CreatedButUnreadableError'
  }
}

/** 登録(POST)の結果の分類 */
export type CreateOutcome =
  /** 登録済み(201 を受信した) */
  | { kind: 'created' }
  /** 登録されていないと確定している(backend が保存前に拒否する 400、415) */
  | { kind: 'rejected'; status: number }
  /** 登録されたか分からない(通信切断、5xx、その他の HTTP 応答など) */
  | { kind: 'unconfirmed' }

/**
 * createCard が投げた例外を、登録の結果に分類する。
 * 登録されていないと確定できるのは、backend が保存前に拒否する 400 と 415 だけ。
 * それ以外は、サーバーに届いて保存された可能性があるため、すべて未確認として扱う。
 */
export function classifyCreateError(error: unknown): CreateOutcome {
  if (error instanceof CreatedButUnreadableError) {
    return { kind: 'created' }
  }
  if (error instanceof HttpError && (error.status === 400 || error.status === 415)) {
    return { kind: 'rejected', status: error.status }
  }
  return { kind: 'unconfirmed' }
}

/**
 * POST /api/cards: カードを1件登録し、登録したカード(201 の本文)を返す(API_DESIGN.md の「9」)。
 * 成功は 201 だけ。201 以外は HttpError、通信失敗は fetch の TypeError がそのまま投げられる。
 * 201 を受信したあとに本文を読めない場合は、登録済みなので CreatedButUnreadableError を投げる。
 * 投げられた例外の分類は classifyCreateError を使う。
 * 自動での再送はしない(再送すると二重に登録されるおそれがあるため)。
 * 入力の最終的な検証は backend が行う。
 */
export async function createCard(request: CreateCardRequest, signal?: AbortSignal): Promise<Card> {
  const response = await fetch('/api/cards', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
    signal,
  })
  if (response.status !== 201) {
    throw new HttpError(response.status)
  }
  try {
    return (await response.json()) as Card
  } catch {
    throw new CreatedButUnreadableError()
  }
}

/** 更新(PUT)の結果の分類 */
export type UpdateOutcome =
  /** 保存されていないと確定している(backend が保存前に拒否する 400) */
  | { kind: 'rejected' }
  /** 該当のカードがない(404) */
  | { kind: 'notFound' }
  /** 保存されたか分からない(通信切断、5xx、その他の HTTP 応答など)。PUT は再送しても二重にならない */
  | { kind: 'unconfirmed' }

/** updateCard / moveCard / deleteCard が投げた例外を、結果に分類する。 */
export function classifyUpdateError(error: unknown): UpdateOutcome {
  if (error instanceof HttpError && error.status === 400) return { kind: 'rejected' }
  if (error instanceof HttpError && error.status === 404) return { kind: 'notFound' }
  return { kind: 'unconfirmed' }
}

/**
 * PUT /api/cards/{id}: カードの内容とステータス(列)を更新する(API_DESIGN.md の「10.2」)。
 * 成功は 200 だけ。200 以外は HttpError、通信失敗は fetch の TypeError がそのまま投げられる。
 * 成功時は、一覧を再取得して画面に反映するため、応答の本文は読まない。
 * 投げられた例外の分類は classifyUpdateError を使う。自動での再送はしない。
 */
export async function updateCard(id: number, request: UpdateCardRequest): Promise<void> {
  const response = await fetch(`/api/cards/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  })
  if (response.status !== 200) {
    throw new HttpError(response.status)
  }
}

/**
 * PUT /api/cards/{id}/position: カードを、表示順の index 番目(0 始まり)に動かす(API_DESIGN.md の「10.3」)。
 * index は DB の position の値ではなく、移動後にそのカードが入る、列に表示されている順のインデックス。
 * listId を省略すると、同じ列の中で動かす。現在の列と異なる listId を渡すと、その列の index 番目へ移動する
 * (Issue #17)。listId を渡したときだけ、本文に含める(省略と、null や不正な値は、API が区別する)。
 * 成功は 200 だけ。それ以外は updateCard と同じ。
 */
export async function moveCard(id: number, index: number, listId?: ListId): Promise<void> {
  const response = await fetch(`/api/cards/${id}/position`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(listId === undefined ? { position: index } : { position: index, listId }),
  })
  if (response.status !== 200) {
    throw new HttpError(response.status)
  }
}

/**
 * DELETE /api/cards/{id}: カードを削除する(API_DESIGN.md の「11」)。
 * 成功は 204 だけ(本文はないので、読まない)。それ以外は updateCard と同じ。
 */
export async function deleteCard(id: number): Promise<void> {
  const response = await fetch(`/api/cards/${id}`, { method: 'DELETE' })
  if (response.status !== 204) {
    throw new HttpError(response.status)
  }
}
