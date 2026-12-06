import type { Card } from '../types/card'

/** HTTP のエラー応答(200 以外)を表すエラー */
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
