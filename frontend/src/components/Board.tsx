import { useRef, useState } from 'react'
import { moveCard } from '../api/cards'
import { LISTS, type Card, type ReloadResult } from '../types/card'
import CardDetailDialog from './CardDetailDialog'
import Column from './Column'

interface Props {
  cards: Card[]
  /**
   * カードを登録・更新・並べ替えした後に、一覧を再取得する。各列の登録フォームと、詳細モーダル、
   * 並べ替えで使う。例外は投げず、結果を返す
   */
  onCardCreated: () => Promise<ReloadResult>
}

/** 並べ替えの結果として、ボードの上に表示する通知 */
type MoveNotice =
  /** 並べ替えに失敗した(保存されていない、または保存されたか分からない) */
  | { kind: 'failed' }
  /** 並べ替えは済んでいるが、その後の一覧の再取得に失敗した(失敗ではないので、警告として表示する) */
  | { kind: 'reloadFailed' }

/** 3列のボード。カードの並びは API の返却順のまま使う。カードの詳細モーダルと、↑ ↓ による並べ替えも扱う */
export default function Board({ cards, onCardCreated }: Props) {
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [moving, setMoving] = useState(false)
  const [notice, setNotice] = useState<MoveNotice | null>(null)
  // state の更新は次の描画まで反映されないため、連打は ref でも同期的に止める
  const movingRef = useRef(false)

  const selectedCard = cards.find((card) => card.id === selectedId) ?? null

  /**
   * カードを、同じ列の中で1つ上(-1)または下(+1)に動かす。
   * 送る値は、DB の position ではなく、列に表示されている順の 0 始まりのインデックス(API_DESIGN.md の「10.3」)。
   */
  async function handleMove(card: Card, delta: -1 | 1) {
    if (movingRef.current) return
    const columnCards = cards.filter((c) => c.listId === card.listId)
    const index = columnCards.findIndex((c) => c.id === card.id)
    const target = index + delta
    if (index < 0 || target < 0 || target >= columnCards.length) return

    movingRef.current = true
    setMoving(true)
    setNotice(null)
    try {
      try {
        await moveCard(card.id, target)
      } catch {
        // 400、404、通信失敗、5xx のどれでも、並べ替えの失敗として扱う(再度の操作は、安全にできる)
        setNotice({ kind: 'failed' })
        return
      }
      // 並べ替えの成功後に、一覧を再取得する。再取得の失敗は、並べ替えの失敗とは区別する
      const reload = await onCardCreated()
      if (reload === 'failed') setNotice({ kind: 'reloadFailed' })
    } finally {
      movingRef.current = false
      setMoving(false)
    }
  }

  return (
    <>
      {notice !== null && (
        <p
          role="alert"
          className={`mb-3 text-sm ${notice.kind === 'reloadFailed' ? 'text-amber-700' : 'text-red-600'}`}
        >
          {notice.kind === 'reloadFailed'
            ? '並べ替えました。ただし、一覧の更新に失敗しました。ページを再読み込みして確認してください。'
            : '並べ替えに失敗しました。'}
        </p>
      )}
      <div className="flex items-start gap-4 overflow-x-auto">
        {LISTS.map((list) => (
          <Column
            key={list.id}
            listId={list.id}
            label={list.label}
            onCreated={onCardCreated}
            cards={cards.filter((card) => card.listId === list.id)}
            busy={moving}
            onOpen={(card) => setSelectedId(card.id)}
            onMove={handleMove}
          />
        ))}
      </div>
      {selectedCard !== null && (
        <CardDetailDialog
          key={selectedCard.id}
          card={selectedCard}
          onChanged={onCardCreated}
          onClose={() => setSelectedId(null)}
        />
      )}
    </>
  )
}
