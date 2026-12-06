import type { Card } from '../types/card'

interface Props {
  card: Card
}

/** カード1枚。タイトルと、期限があれば期限を表示する */
export default function CardItem({ card }: Props) {
  return (
    <li className="rounded bg-white p-3 shadow-sm">
      <p className="break-words">{card.title}</p>
      {card.dueDate !== null && (
        <p className="mt-1 text-sm text-slate-500">期限: {card.dueDate}</p>
      )}
    </li>
  )
}
