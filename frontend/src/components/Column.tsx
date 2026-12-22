import { useRef, type DragEvent } from 'react'
import type { Card, ListId, ReloadResult } from '../types/card'
import AddCardForm from './AddCardForm'
import CardItem from './CardItem'

interface Props {
  listId: ListId
  label: string
  cards: Card[]
  /** カードを登録した後に、一覧を再取得する(登録フォームに渡す) */
  onCreated: () => Promise<ReloadResult>
  /** ドラッグ中のカードの id。ドラッグしていないときは null */
  draggedId: number | null
  /** ドラッグを受け付けるか(移動の通信・再取得中、または一覧が古い間は false) */
  dragEnabled: boolean
  /**
   * この列への挿入位置。ドラッグ中のカードを除いた並びでの、0 始まりのインデックス(API の position と同じ基準)。
   * この列が、ドロップの対象でない場合は null
   */
  dropIndex: number | null
  onOpen: (card: Card) => void
  /** ドラッグを始めたとき。受け付けない場合は false を返す(ドラッグが中止される) */
  onDragStart: (card: Card) => boolean
  onDragEnd: () => void
  /** この列の上をドラッグしている間、挿入位置が決まるたびに呼ぶ */
  onDragOverList: (listId: ListId, index: number) => void
  /** この列の外へ出たとき */
  onDragLeaveList: (listId: ListId) => void
  /** この列の上で、ドロップしたとき */
  onDropOnList: (listId: ListId, index: number) => void
}

/** 1列分。cards はこの列のカードだけを、表示順で受け取る。ドロップの受け付けと、挿入位置の計算も行う */
export default function Column({
  listId,
  label,
  cards,
  onCreated,
  draggedId,
  dragEnabled,
  dropIndex,
  onOpen,
  onDragStart,
  onDragEnd,
  onDragOverList,
  onDragLeaveList,
  onDropOnList,
}: Props) {
  const listRef = useRef<HTMLUListElement>(null)

  // ドラッグ中のカードを除いた並び。挿入位置は、この並びでのインデックスで表す
  const others = cards.filter((card) => card.id !== draggedId)
  const lineBeforeId = dropIndex !== null && dropIndex < others.length ? others[dropIndex].id : null
  const lineAtEnd = dropIndex !== null && dropIndex >= others.length
  const isOver = dropIndex !== null

  /**
   * マウスの縦位置(y)から、この列の中の挿入位置を決める(現行アプリと同じ方式)。
   * ドラッグ中のカードは、比べる対象に入れない。あるカードの中央より上なら、そのカードの前。
   * すべてのカードの中央より下(またはカードがない)なら、末尾(= ドラッグ中のカードを除いた件数)。
   */
  function indexAt(clientY: number): number {
    const items = Array.from(listRef.current?.querySelectorAll<HTMLElement>('li[data-card-id]') ?? [])
    let index = 0
    for (const item of items) {
      if (item.dataset.cardId === String(draggedId)) continue
      const rect = item.getBoundingClientRect()
      if (clientY < rect.top + rect.height / 2) return index
      index++
    }
    return index
  }

  function handleDragOver(event: DragEvent<HTMLElement>) {
    // カードをドラッグしていないとき(ファイルや文字列のドラッグなど)や、受け付けない間は、何もしない
    if (draggedId === null || !dragEnabled) return
    // 既定では「ここにはドロップできない」ため、preventDefault で「ドロップしてよい」と知らせる
    event.preventDefault()
    event.dataTransfer.dropEffect = 'move'
    onDragOverList(listId, indexAt(event.clientY))
  }

  function handleDragLeave(event: DragEvent<HTMLElement>) {
    // 列の中の別の部品(カード、見出し、フォームなど)へ移っただけのときは、強調と線を消さない
    if (event.currentTarget.contains(event.relatedTarget as Node | null)) return
    onDragLeaveList(listId)
  }

  function handleDrop(event: DragEvent<HTMLElement>) {
    if (draggedId === null || !dragEnabled) return
    event.preventDefault()
    onDropOnList(listId, indexAt(event.clientY))
  }

  return (
    <section
      onDragOver={handleDragOver}
      onDragLeave={handleDragLeave}
      onDrop={handleDrop}
      className={`w-70 shrink-0 rounded-lg p-3 ${
        isOver ? 'bg-blue-100 outline-3 outline-dashed outline-blue-600' : 'bg-slate-200'
      }`}
    >
      <h2 className="mb-3 flex items-center justify-between font-bold">
        {label}
        <span className="rounded-full bg-slate-300 px-2 text-sm font-normal">
          {cards.length}
        </span>
      </h2>
      <AddCardForm listId={listId} label={label} onCreated={onCreated} />
      {cards.length === 0 ? (
        // カードのない列にも、ドロップできる。挿入位置の線は、この表示の下に出す
        <p
          className={`py-4 text-center text-sm text-slate-500 ${
            lineAtEnd ? 'shadow-[0_4px_0_#2563eb]' : ''
          }`}
        >
          カードはありません
        </p>
      ) : (
        <ul
          ref={listRef}
          className={`flex flex-col gap-2 ${lineAtEnd ? 'shadow-[0_4px_0_#2563eb]' : ''}`}
        >
          {cards.map((card) => (
            <CardItem
              key={card.id}
              card={card}
              dragEnabled={dragEnabled}
              isDragging={card.id === draggedId}
              showLineBefore={card.id === lineBeforeId}
              onOpen={onOpen}
              onDragStart={onDragStart}
              onDragEnd={onDragEnd}
            />
          ))}
        </ul>
      )}
    </section>
  )
}
