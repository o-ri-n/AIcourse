import { LISTS, type Card } from '../types/card'
import Column from './Column'

interface Props {
  cards: Card[]
}

/** 3列のボード。カードの並びは API の返却順のまま使う */
export default function Board({ cards }: Props) {
  return (
    <div className="flex items-start gap-4 overflow-x-auto">
      {LISTS.map((list) => (
        <Column
          key={list.id}
          label={list.label}
          cards={cards.filter((card) => card.listId === list.id)}
        />
      ))}
    </div>
  )
}
