import { useEffect, useState } from 'react'
import { fetchCards, HttpError } from './api/cards'
import Board from './components/Board'
import type { Card } from './types/card'

type State =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'success'; cards: Card[] }

function toErrorMessage(error: unknown): string {
  if (error instanceof HttpError) {
    return `サーバーがエラーを返しました(HTTP ${error.status})。`
  }
  return 'サーバーに接続できませんでした。backend が起動しているか確認してください。'
}

export default function App() {
  const [state, setState] = useState<State>({ status: 'loading' })

  useEffect(() => {
    // 画面が閉じられたとき(StrictMode の再実行を含む)に、不要な通信を中止する
    const controller = new AbortController()

    fetchCards(controller.signal)
      .then((cards) => setState({ status: 'success', cards }))
      .catch((error: unknown) => {
        if (controller.signal.aborted) return // 中止は失敗として扱わない
        setState({ status: 'error', message: toErrorMessage(error) })
      })

    return () => controller.abort()
  }, [])

  return (
    <div className="min-h-screen bg-slate-100 text-slate-800">
      <header className="bg-slate-800 px-6 py-4 text-white">
        <h1 className="text-xl font-bold">タスク管理ボード</h1>
      </header>
      <main className="p-6">
        {state.status === 'loading' && (
          <p role="status" className="text-slate-600">読み込み中...</p>
        )}
        {state.status === 'error' && (
          <p role="alert" className="rounded border border-red-300 bg-red-50 p-4 text-red-700">
            {state.message}
          </p>
        )}
        {state.status === 'success' && <Board cards={state.cards} />}
      </main>
    </div>
  )
}
