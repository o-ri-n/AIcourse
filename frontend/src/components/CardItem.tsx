import { PRIORITIES, type Card } from '../types/card'

interface Props {
  card: Card
  /** 列の先頭のカードか(「↑」を押せなくする) */
  isFirst: boolean
  /** 列の末尾のカードか(「↓」を押せなくする) */
  isLast: boolean
  /** 並べ替えの通信中か(「↑」「↓」を押せなくする) */
  busy: boolean
  /** カードをクリックしたとき(詳細モーダルを開く) */
  onOpen: (card: Card) => void
  /** 「↑」(-1)、「↓」(+1) を押したとき */
  onMove: (card: Card, delta: -1 | 1) => void
}

const PRIORITY_STYLES: Record<Card['priority'], string> = {
  low: 'bg-sky-100 text-sky-800',
  medium: 'bg-slate-100 text-slate-700',
  high: 'bg-red-100 text-red-800',
}

/** カード1枚。タイトル、期限(あれば)、優先度を表示し、クリックで詳細を開く。「↑」「↓」で同じ列の中を動かす */
export default function CardItem({ card, isFirst, isLast, busy, onOpen, onMove }: Props) {
  const priorityLabel = PRIORITIES.find((p) => p.id === card.priority)?.label ?? card.priority
  const arrowClass =
    'rounded border border-slate-300 px-1.5 text-sm leading-5 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40'
  return (
    <li className="flex items-start gap-2 rounded bg-white p-3 shadow-sm">
      <button type="button" onClick={() => onOpen(card)} className="min-w-0 flex-1 text-left">
        <p className="break-words">{card.title}</p>
        {card.dueDate !== null && (
          <p className="mt-1 text-sm text-slate-500">期限: {card.dueDate}</p>
        )}
        <span className={`mt-1 inline-block rounded px-1.5 text-xs ${PRIORITY_STYLES[card.priority]}`}>
          優先度: {priorityLabel}
        </span>
      </button>
      <div className="flex shrink-0 flex-col gap-1">
        <button
          type="button"
          aria-label="上へ移動"
          disabled={isFirst || busy}
          onClick={() => onMove(card, -1)}
          className={arrowClass}
        >
          ↑
        </button>
        <button
          type="button"
          aria-label="下へ移動"
          disabled={isLast || busy}
          onClick={() => onMove(card, 1)}
          className={arrowClass}
        >
          ↓
        </button>
      </div>
    </li>
  )
}
