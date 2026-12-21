import { useRef, useState, type SubmitEvent } from 'react'
import { classifyCreateError, createCard, type CreateOutcome } from '../api/cards'
import type { ListId, ReloadResult } from '../types/card'

interface Props {
  listId: ListId
  /** 列の見出し(入力欄の名前に使う) */
  label: string
  /** 一覧を再取得する。例外は投げず、結果を返す */
  onCreated: () => Promise<ReloadResult>
}

/** 登録の結果として、フォームの下に表示する通知 */
type Notice =
  /** 登録されていないと確定している(HTTP 400、415) */
  | { kind: 'rejected'; status: number }
  /** 登録されたか分からない。reloadFailed は、確認のための一覧の再取得にも失敗したこと */
  | { kind: 'unconfirmed'; reloadFailed: boolean }
  /** 登録は済んでいるが、その後の一覧の再取得に失敗した(登録の失敗ではないので、警告として表示する) */
  | { kind: 'reloadFailed' }

function toNoticeMessage(notice: Notice): string {
  switch (notice.kind) {
    case 'reloadFailed':
      return '登録しました。ただし、一覧の更新に失敗しました。ページを再読み込みして確認してください。'
    case 'rejected':
      return `登録に失敗しました（HTTP ${notice.status}）。`
    case 'unconfirmed':
      return notice.reloadFailed
        ? '登録できたか確認できませんでした。一覧の再取得にも失敗しました。ページを再読み込みして確認してから、必要に応じて再度追加してください。'
        : '登録できたか確認できませんでした。一覧を確認してから、必要に応じて再度追加してください。'
  }
}

/**
 * 1列分のカード登録フォーム。タイトルと、任意の期限を入力する。
 * 送信すると POST /api/cards で登録する。結果は3つに分けて扱う(classifyCreateError)。
 * - 登録済み: 入力欄を空にして、ロックを解除し、一覧を再取得する。再取得に失敗したら、警告を表示する。
 * - 登録されていないと確定(400、415): 入力を残し、ロックを解除して、通知を表示する。
 * - 未確認(通信切断、5xx など): 入力を残し、ロックを保ったまま一覧を再取得して、通知を表示する。
 *   再取得の結果だけでは、登録の成否を断定しない。POST は自動で再送しない。
 * 入力の最終的な検証は backend が行う。ここでの空欄チェックは、無駄な通信を避けるためのもの。
 */
export default function AddCardForm({ listId, label, onCreated }: Props) {
  const [title, setTitle] = useState('')
  const [dueDate, setDueDate] = useState('')
  const [titleError, setTitleError] = useState<string | null>(null)
  const [notice, setNotice] = useState<Notice | null>(null)
  const [submitting, setSubmitting] = useState(false)
  // state の更新は次の描画まで反映されないため、連打や Enter の連続入力は ref でも同期的に止める
  const submittingRef = useRef(false)
  // 送信操作の番号。古い操作の結果で、新しい操作の通知を上書きしないために使う
  const opRef = useRef(0)
  const titleId = `title-${listId}`
  const dueDateId = `due-date-${listId}`
  const titleErrorId = `title-error-${listId}`
  const noticeId = `notice-${listId}`

  async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    // ページの再読み込みや遷移を防ぐ
    event.preventDefault()
    if (submittingRef.current) return

    // 空欄チェックで拒否される場合も、新しい操作として扱い、前の通知を消す
    const op = ++opRef.current
    setNotice(null)

    // 空文字、半角・全角スペースだけのタイトルは送信しない(trim は全角スペースも取り除く)
    if (title.trim() === '') {
      setTitleError('タイトルを入力してください。')
      return
    }
    setTitleError(null)

    submittingRef.current = true
    setSubmitting(true)
    let created = false
    try {
      // title は加工せずに送る(前後の空白の除去などは backend が行う)。期限が空なら null(期限なし)
      let outcome: CreateOutcome
      try {
        await createCard({ title, listId, dueDate: dueDate === '' ? null : dueDate })
        outcome = { kind: 'created' }
      } catch (error) {
        outcome = classifyCreateError(error) // 201 を受信して本文が読めない場合も 'created'
      }

      if (outcome.kind === 'created') {
        // 登録の成功が確定した直後に入力欄を空にする。ロックの解除(下の finally)より先に行う
        setTitle('')
        setDueDate('')
        created = true
      } else if (outcome.kind === 'rejected') {
        // 登録されていないと確定している。入力は残し、再取得はしない
        setNotice({ kind: 'rejected', status: outcome.status })
      } else {
        // 登録されたか分からない。入力は残し、ロックを保ったまま、確認のために一覧を再取得する。
        // 再取得に成功しても、登録の成否は断定しない(利用者が一覧を見て確認する)
        setNotice({ kind: 'unconfirmed', reloadFailed: false })
        const reload = await onCreated()
        if (op === opRef.current && reload === 'failed') {
          setNotice({ kind: 'unconfirmed', reloadFailed: true })
        }
      }
    } finally {
      // どの結果でも(確認のための再取得の成功・失敗・中止を含む)、必ず送信中を解除する
      submittingRef.current = false
      setSubmitting(false)
    }

    if (!created) return
    // 登録済みの場合は、ロックの解除後に一覧を再取得する。再取得の結果は、登録の成否には影響しない。
    // onCreated は例外を投げない。失敗しても、登録は済んでいるので、警告として知らせる。
    // 再取得の間に新しい操作が始まっていたら、古い操作の結果で新しい通知を上書きしないよう、何も表示しない。
    const reload = await onCreated()
    if (op === opRef.current && reload === 'failed') {
      setNotice({ kind: 'reloadFailed' })
    }
  }

  return (
    <form onSubmit={handleSubmit} className="mb-3 flex flex-col gap-2">
      <input
        id={titleId}
        name="title"
        type="text"
        value={title}
        onChange={(event) => {
          setTitle(event.target.value)
          setTitleError(null) // 修正を始めたら、エラー表示を消す
          // 登録されていないと確定した通知も、修正を始めたら消す(未確認の通知は、次の送信まで残す)
          setNotice((current) => (current?.kind === 'rejected' ? null : current))
        }}
        disabled={submitting}
        aria-invalid={titleError !== null}
        aria-describedby={titleError !== null ? titleErrorId : undefined}
        placeholder="カードのタイトル"
        aria-label={`${label}に追加するカードのタイトル`}
        className="w-full rounded border border-slate-300 bg-white px-2 py-1"
      />
      <div className="flex items-center gap-2 text-sm">
        <label htmlFor={dueDateId} className="shrink-0 text-slate-600">
          期限(任意)
        </label>
        <input
          id={dueDateId}
          type="date"
          value={dueDate}
          onChange={(event) => setDueDate(event.target.value)}
          disabled={submitting}
          className="min-w-0 flex-1 rounded border border-slate-300 bg-white px-2 py-1"
        />
      </div>
      <button
        type="submit"
        disabled={submitting}
        aria-label={`${label}にカードを追加`}
        className="rounded bg-slate-700 px-3 py-1 text-white hover:bg-slate-600 disabled:cursor-not-allowed disabled:opacity-50"
      >
        {submitting ? '追加中...' : '追加'}
      </button>
      {titleError !== null && (
        <p id={titleErrorId} role="alert" className="text-sm text-red-600">
          {titleError}
        </p>
      )}
      {notice !== null && (
        <p
          id={noticeId}
          role="alert"
          className={`text-sm ${notice.kind === 'reloadFailed' ? 'text-amber-700' : 'text-red-600'}`}
        >
          {toNoticeMessage(notice)}
        </p>
      )}
    </form>
  )
}
