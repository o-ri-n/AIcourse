import type { DragEvent } from 'react'
import { PRIORITIES, type Card } from '../types/card'

interface Props {
  card: Card
  /** ドラッグできるか(移動の通信・再取得中、または一覧が古い間は false) */
  dragEnabled: boolean
  /** このカードをドラッグしているか(半透明にする) */
  isDragging: boolean
  /** このカードの上(直前)に、挿入位置の青い線を表示するか */
  showLineBefore: boolean
  /** カードをクリックしたとき(詳細モーダルを開く) */
  onOpen: (card: Card) => void
  /** ドラッグを始めたとき。受け付けない場合(通信中、一覧が古い間)は false を返し、ドラッグを中止する */
  onDragStart: (card: Card) => boolean
  /** ドラッグが終わったとき(ドロップ、列の外での解放、Esc でのキャンセルのいずれも) */
  onDragEnd: () => void
}

const PRIORITY_STYLES: Record<Card['priority'], string> = {
  low: 'bg-sky-100 text-sky-800',
  medium: 'bg-slate-100 text-slate-700',
  high: 'bg-red-100 text-red-800',
}

/**
 * カード1枚。タイトル、期限(あれば)、優先度を表示し、クリックで詳細を開く。
 * ブラウザ標準のドラッグ&ドロップで、つかんで動かせる(移動先の判定と保存は、Column と Board が行う)。
 */
export default function CardItem({
  card,
  dragEnabled,
  isDragging,
  showLineBefore,
  onOpen,
  onDragStart,
  onDragEnd,
}: Props) {
  const priorityLabel = PRIORITIES.find((p) => p.id === card.priority)?.label ?? card.priority
  // 挿入位置の線は、レイアウトがずれないよう、box-shadow で描く(カードの間の隙間に出る)
  const shadow = showLineBefore
    ? 'shadow-[0_-4px_0_#2563eb,0_1px_2px_rgba(0,0,0,0.2)]'
    : 'shadow-sm'

  function handleDragStart(event: DragEvent<HTMLLIElement>) {
    // 受け付けない間(通信中、一覧が古い間)は、ドラッグを中止する(Board 側でも、同期的に確認する)
    if (!dragEnabled || !onDragStart(card)) {
      event.preventDefault()
      return
    }
    // Firefox は、ドラッグするデータを設定しないと、ドラッグが始まらない
    event.dataTransfer.setData('text/plain', String(card.id))
    event.dataTransfer.effectAllowed = 'move'
  }

  return (
    <li
      data-card-id={card.id}
      draggable={dragEnabled}
      onDragStart={handleDragStart}
      onDragEnd={onDragEnd}
      className={`flex items-start gap-2 rounded bg-white p-3 ${shadow} ${
        dragEnabled ? 'cursor-grab' : ''
      } ${isDragging ? 'opacity-50' : ''}`}
    >
      <button type="button" onClick={() => onOpen(card)} className="min-w-0 flex-1 text-left">
        <p className="break-words">{card.title}</p>
        {card.dueDate !== null && (
          <p className="mt-1 text-sm text-slate-500">期限: {card.dueDate}</p>
        )}
        <span className={`mt-1 inline-block rounded px-1.5 text-xs ${PRIORITY_STYLES[card.priority]}`}>
          優先度: {priorityLabel}
        </span>
      </button>
    </li>
  )
}
