import { useRef, useState, type ChangeEvent } from 'react'
import { moveCard } from '../api/cards'
import { LISTS, type Card, type ListId, type ReloadResult } from '../types/card'
import CardDetailDialog from './CardDetailDialog'
import Column from './Column'
import { SORT_OPTIONS, sortCards, type SortMode } from '../utils/sortCards'

interface Props {
  cards: Card[]
  /**
   * カードを登録・更新・移動した後に、一覧を再取得する。各列の登録フォームと、詳細モーダル、
   * ドラッグ&ドロップによる移動で使う。例外は投げず、結果を返す
   */
  onCardCreated: () => Promise<ReloadResult>
}

/** 移動の結果として、ボードの上に表示する通知 */
type MoveNotice =
  /** 移動に失敗した(保存されていない、または保存されたか分からない) */
  | { kind: 'failed' }
  /** 移動は済んでいるが、その後の一覧の再取得に失敗した(失敗ではないので、警告として表示する) */
  | { kind: 'reloadFailed' }

/** ドロップの対象(列と、その列への挿入位置。ドラッグ中のカードを除いた並びでの、0 始まりのインデックス) */
interface DropTarget {
  listId: ListId
  index: number
}

/**
 * 3列のボード。カードの並びは API の返却順のまま使う。カードの詳細モーダルと、
 * ドラッグ&ドロップによる移動(同じ列の中の並べ替えと、別の列への移動)も扱う。
 */
export default function Board({ cards, onCardCreated }: Props) {
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [moving, setMoving] = useState(false)
  const [notice, setNotice] = useState<MoveNotice | null>(null)
  const [draggedId, setDraggedId] = useState<number | null>(null)
  const [dropTarget, setDropTarget] = useState<DropTarget | null>(null)
  // 一覧の再取得に失敗した時点の cards。この cards が表示されている間は、画面が古い可能性がある
  const [staleBase, setStaleBase] = useState<Card[] | null>(null)
  // state の更新は次の描画まで反映されないため、連打は ref でも同期的に止める
  const movingRef = useRef(false)
  // 列の中の表示順。画面の表示だけの状態で、保存しない(再読み込みで、手動順に戻る)
  const [sortMode, setSortMode] = useState<SortMode>('manual')

  const selectedCard = cards.find((card) => card.id === selectedId) ?? null
  // 再取得に成功すると、cards が新しい配列になり、自動的に false に戻る
  const stale = staleBase !== null && staleBase === cards
  // 移動の通信・再取得中と、画面が古い間は、ドラッグを受け付けない(古い並びで、位置を数えないため)。
  // ソート中も受け付けない(表示順が、DB の並び順(手動順)と違うため)
  const dragEnabled = !moving && !stale && sortMode === 'manual'

  function clearDrag() {
    setDraggedId(null)
    setDropTarget(null)
  }

  /** ドラッグの開始を受け付けるか。通信中と、画面が古い間は、同期的に確認して、受け付けない(false) */
  function handleDragStart(card: Card): boolean {
    if (movingRef.current || stale || sortMode !== 'manual') return false
    // 前の移動の失敗の通知は、次のドラッグを始めたときに消す(登録や編集で再取得した場合も、ここで消える)
    setNotice(null)
    setDraggedId(card.id)
    setDropTarget(null)
    return true
  }

  function handleDragOverList(listId: ListId, index: number) {
    // 同じ値のときは、state を変えない(dragover は頻繁に発生するため、不要な描画を避ける)
    setDropTarget((prev) =>
      prev !== null && prev.listId === listId && prev.index === index ? prev : { listId, index },
    )
  }

  function handleDragLeaveList(listId: ListId) {
    setDropTarget((prev) => (prev !== null && prev.listId === listId ? null : prev))
  }

  /**
   * ドロップされたカードを、指定の列の、指定の位置へ移動する(API_DESIGN.md の「10.3」)。
   * index は、ドラッグ中のカードを除いた並びでの挿入位置で、API の position(移動後の、そのカードの位置)と同じ。
   * 同じ列では、現在の表示順のインデックスと同じ index なら、元の位置なので、API を呼ばない(保存しない)。
   */
  async function handleDropOnList(listId: ListId, index: number) {
    const dragged = cards.find((card) => card.id === draggedId) ?? null
    clearDrag()
    if (dragged === null || movingRef.current || stale || sortMode !== 'manual') return

    const sameList = dragged.listId === listId
    if (sameList) {
      const currentIndex = cards.filter((c) => c.listId === listId).findIndex((c) => c.id === dragged.id)
      if (currentIndex < 0 || index === currentIndex) return // 元の位置。何も変えず、保存もしない
    }

    movingRef.current = true
    setMoving(true)
    setNotice(null)
    try {
      try {
        await moveCard(dragged.id, index, sameList ? undefined : listId)
      } catch {
        // 400、404、通信失敗、5xx のどれでも、移動の失敗として扱う。自動での再送はしない。
        // 保存されたか分からない場合があるため、一覧を再取得して、表示を DB に合わせる(再取得は読み取りだけ)
        setNotice({ kind: 'failed' })
        if ((await onCardCreated()) === 'failed') setStaleBase(cards)
        return
      }
      // 移動の成功後に、一覧を再取得する。再取得の失敗は、移動の失敗とは区別する。
      // 失敗した場合は、画面が古いため、再取得に成功するまで、次のドラッグを止める
      if ((await onCardCreated()) === 'failed') {
        setNotice({ kind: 'reloadFailed' })
        setStaleBase(cards)
      }
    } finally {
      movingRef.current = false
      setMoving(false)
    }
  }

  /** 並び順の切り替え。画面の表示だけを変える(API は呼ばない。DB の並び順は変わらない) */
  function handleSortChange(event: ChangeEvent<HTMLSelectElement>) {
    // 移動の通信中・再取得中と、ドラッグ中は、切り替えない(選択欄の disabled に加えた、入口での防御)
    if (movingRef.current || draggedId !== null) return
    const next = SORT_OPTIONS.find((option) => option.id === event.target.value)
    if (next !== undefined) setSortMode(next.id)
  }

  /** 一覧の再取得だけをやり直す(移動の再送はしない)。成功すると、画面が最新になり、ドラッグできるようになる */
  async function handleRetryReload() {
    if (movingRef.current) return
    movingRef.current = true
    setMoving(true)
    try {
      if ((await onCardCreated()) === 'ok') setNotice(null)
    } finally {
      movingRef.current = false
      setMoving(false)
    }
  }

  return (
    <>
      <div className="mb-3 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm">
        <label className="flex items-center gap-2">
          並び順
          <select
            value={sortMode}
            onChange={handleSortChange}
            disabled={moving || draggedId !== null}
            className="rounded border border-slate-300 bg-white px-2 py-1 disabled:cursor-not-allowed disabled:opacity-40"
          >
            {SORT_OPTIONS.map((option) => (
              <option key={option.id} value={option.id}>
                {option.label}
              </option>
            ))}
          </select>
        </label>
        {sortMode !== 'manual' && (
          <p className="text-slate-600">
            表示順だけを変えています。ソート中は、カードをドラッグできません。「手動順」に戻すと動かせます。
          </p>
        )}
      </div>
      {notice?.kind === 'failed' && (
        <p role="alert" className="mb-3 text-sm text-red-600">
          移動に失敗しました。
        </p>
      )}
      {stale && (
        <div role="alert" className="mb-3 flex items-center gap-3 text-sm text-amber-700">
          <span>
            {notice?.kind === 'reloadFailed' ? '移動しました。ただし、' : ''}
            一覧の更新に失敗しました。表示が古い可能性があるため、更新するまでカードを動かせません。
          </span>
          <button
            type="button"
            onClick={handleRetryReload}
            disabled={moving}
            className="shrink-0 rounded border border-amber-600 px-2 py-0.5 hover:bg-amber-100 disabled:cursor-not-allowed disabled:opacity-40"
          >
            一覧を更新する
          </button>
        </div>
      )}
      <div className="flex items-start gap-4 overflow-x-auto">
        {LISTS.map((list) => (
          <Column
            key={list.id}
            listId={list.id}
            label={list.label}
            onCreated={onCardCreated}
            cards={sortCards(
              cards.filter((card) => card.listId === list.id),
              sortMode,
            )}
            draggedId={draggedId}
            dragEnabled={dragEnabled}
            dropIndex={dropTarget !== null && dropTarget.listId === list.id ? dropTarget.index : null}
            onOpen={(card) => setSelectedId(card.id)}
            onDragStart={handleDragStart}
            onDragEnd={clearDrag}
            onDragOverList={handleDragOverList}
            onDragLeaveList={handleDragLeaveList}
            onDropOnList={handleDropOnList}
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
