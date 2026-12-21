import { LISTS, type Card, type ReloadResult } from '../types/card'
import Column from './Column'

interface Props {
  cards: Card[]
  /** カードを登録した後に、一覧を再取得する。各列の登録フォームに渡す */
  onCardCreated: () => Promise<ReloadResult>
}

/** 3列のボード。カードの並びは API の返却順のまま使う */
export default function Board({ cards, onCardCreated }: Props) {
  return (
    <div className="flex items-start gap-4 overflow-x-auto">
      {LISTS.map((list) => (
        <Column
          key={list.id}
          listId={list.id}
          label={list.label}
          onCreated={onCardCreated}
          cards={cards.filter((card) => card.listId === list.id)}
        />
      ))}
    </div>
  )
}
