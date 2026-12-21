import { useCallback, useEffect, useRef, useState } from 'react'
import { fetchCards, HttpError } from './api/cards'
import Board from './components/Board'
import type { Card, ReloadResult } from './types/card'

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
  // 発行した取得の最新の番号
  const latestSeq = useRef(0)
  // 画面に反映済みの取得の番号。これより古い取得の結果は、画面に反映しない
  const appliedSeq = useRef(0)
  // 画面が開いている間だけ有効な AbortController(初回取得と一覧の再取得で使用する)
  const lifetime = useRef<AbortController | null>(null)

  /**
   * カードを取得して、新しい結果だけを画面に反映する。
   * 反映した場合と、自分より新しい取得がすでに反映済みの場合は 'covered'、中止された場合は 'aborted' を返す。
   * 取得に失敗し、かつ自分より新しい取得が反映されていない場合は、例外を投げる。
   */
  const load = useCallback(async (signal: AbortSignal): Promise<'covered' | 'aborted'> => {
    const seq = ++latestSeq.current
    try {
      const cards = await fetchCards(signal)
      if (signal.aborted) return 'aborted' // 画面が閉じられた後の結果は、反映しない
      if (seq > appliedSeq.current) {
        appliedSeq.current = seq
        setState({ status: 'success', cards })
      }
      return 'covered'
    } catch (error) {
      if (signal.aborted) return 'aborted' // 中止は失敗として扱わない
      if (appliedSeq.current > seq) return 'covered' // 新しい取得が反映済みなので、画面は古くない
      throw error
    }
  }, [])

  /**
   * 一覧を再取得する(カードの登録後に呼ぶ)。読み込み中の表示には戻さず、失敗しても画面の state は変えない。
   * 例外は投げず、結果を ReloadResult で返す。
   */
  const reloadCards = useCallback(async (): Promise<ReloadResult> => {
    const signal = lifetime.current?.signal
    if (signal === undefined || signal.aborted) return 'aborted'
    try {
      return (await load(signal)) === 'covered' ? 'ok' : 'aborted'
    } catch {
      return signal.aborted ? 'aborted' : 'failed'
    }
  }, [load])

  useEffect(() => {
    // 画面が閉じられたとき(StrictMode の再実行を含む)に、不要な通信を中止する
    const controller = new AbortController()
    lifetime.current = controller

    load(controller.signal).catch((error: unknown) => {
      if (controller.signal.aborted) return // 中止は失敗として扱わない
      setState({ status: 'error', message: toErrorMessage(error) })
    })

    return () => controller.abort()
  }, [load])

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
        {state.status === 'success' && <Board cards={state.cards} onCardCreated={reloadCards} />}
      </main>
    </div>
  )
}
