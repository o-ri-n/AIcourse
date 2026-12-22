import type { Card, Priority } from '../types/card'

/** 列の中の、カードの表示順。'manual' 以外は、表示だけの並べ替えで、DB の並び順(position)は変えない */
export type SortMode = 'manual' | 'priority' | 'dueDate'

/** 並び順の選択肢。配列の順が、選択欄の表示順 */
export const SORT_OPTIONS: readonly { id: SortMode; label: string }[] = [
  { id: 'manual', label: '手動順' },
  { id: 'priority', label: '優先度順(高 → 低)' },
  { id: 'dueDate', label: '期限順(近い順)' },
]

/** 優先度の並び順(小さいほど上) */
const PRIORITY_RANK: Record<Priority, number> = { high: 0, medium: 1, low: 2 }

/**
 * 1つの列のカードを、指定の並び順で、新しい配列として返す。引数の配列とカードは、変更しない。
 * cards は、手動順(API が返した順 = position、id の順)で受け取る。
 * - 'manual': 受け取った順のまま。
 * - 'priority': 高 → 中 → 低。
 * - 'dueDate': 期限が近い順(過去の日付は、最も上)。期限なし(null)は、最後。
 * 同値のカードは、手動順を保つ(元の位置で、決着をつける。sort の安定性に頼らない)。
 */
export function sortCards(cards: readonly Card[], mode: SortMode): Card[] {
  const indexed = cards.map((card, index) => ({ card, index }))
  if (mode !== 'manual') {
    indexed.sort((a, b) => compare(a.card, b.card, mode) || a.index - b.index)
  }
  return indexed.map((item) => item.card)
}

function compare(a: Card, b: Card, mode: Exclude<SortMode, 'manual'>): number {
  if (mode === 'priority') return PRIORITY_RANK[a.priority] - PRIORITY_RANK[b.priority]
  // 期限(YYYY-MM-DD)は、文字列の比較で、日付の順になる。期限なしは、最後
  if (a.dueDate === b.dueDate) return 0
  if (a.dueDate === null) return 1
  if (b.dueDate === null) return -1
  return a.dueDate < b.dueDate ? -1 : 1
}
