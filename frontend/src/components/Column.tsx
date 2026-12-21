import type { Card, ListId, ReloadResult } from '../types/card'
import AddCardForm from './AddCardForm'
import CardItem from './CardItem'

interface Props {
  listId: ListId
  label: string
  cards: Card[]
  /** カードを登録した後に、一覧を再取得する(登録フォームに渡す) */
  onCreated: () => Promise<ReloadResult>
  /** 並べ替えの通信中か */
  busy: boolean
  onOpen: (card: Card) => void
  onMove: (card: Card, delta: -1 | 1) => void
}

/** 1列分。cards はこの列のカードだけを、表示順で受け取る */
export default function Column({ listId, label, cards, onCreated, busy, onOpen, onMove }: Props) {
  return (
    <section className="w-70 shrink-0 rounded-lg bg-slate-200 p-3">
      <h2 className="mb-3 flex items-center justify-between font-bold">
        {label}
        <span className="rounded-full bg-slate-300 px-2 text-sm font-normal">
          {cards.length}
        </span>
      </h2>
      <AddCardForm listId={listId} label={label} onCreated={onCreated} />
      {cards.length === 0 ? (
        <p className="py-4 text-center text-sm text-slate-500">カードはありません</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {cards.map((card, index) => (
            <CardItem
              key={card.id}
              card={card}
              isFirst={index === 0}
              isLast={index === cards.length - 1}
              busy={busy}
              onOpen={onOpen}
              onMove={onMove}
            />
          ))}
        </ul>
      )}
    </section>
  )
}
