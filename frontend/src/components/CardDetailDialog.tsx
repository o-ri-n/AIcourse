import { useEffect, useRef, useState, type SubmitEvent } from 'react'
import { classifyUpdateError, deleteCard, updateCard } from '../api/cards'
import { LISTS, PRIORITIES, type Card, type ListId, type Priority, type ReloadResult } from '../types/card'

interface Props {
  card: Card
  /** 保存した後に、一覧を再取得する。例外は投げず、結果を返す */
  onChanged: () => Promise<ReloadResult>
  onClose: () => void
}

/** 保存の結果として、モーダルの中に表示する通知 */
type Notice =
  /** 保存されていないと確定している(HTTP 400) */
  | { kind: 'rejected' }
  /** 該当のカードがない(HTTP 404) */
  | { kind: 'notFound' }
  /** 保存されたか分からない(通信の失敗、5xx など)。PUT は再送しても二重にならないので、もう一度保存できる */
  | { kind: 'unconfirmed' }
  /** 保存は済んでいるが、その後の一覧の再取得に失敗した(保存の失敗ではないので、警告として表示する) */
  | { kind: 'reloadFailed' }
  /** 削除できたか分からない(通信の失敗、5xx など) */
  | { kind: 'deleteFailed' }
  /** 削除は済んでいるが、その後の一覧の再取得に失敗した(削除の失敗ではないので、警告として表示する) */
  | { kind: 'deletedReloadFailed' }

function toNoticeMessage(notice: Notice): string {
  switch (notice.kind) {
    case 'rejected':
      return '保存に失敗しました(HTTP 400)。入力を確認してください。'
    case 'notFound':
      return 'カードが見つかりません。ページを再読み込みして確認してください。'
    case 'unconfirmed':
      return '保存に失敗した可能性があります。もう一度保存してください。'
    case 'reloadFailed':
      return '保存しました。ただし、一覧の更新に失敗しました。ページを再読み込みして確認してください。'
    case 'deleteFailed':
      return '削除に失敗した可能性があります。ページを再読み込みして確認してください。'
    case 'deletedReloadFailed':
      return '削除しました。ただし、一覧の更新に失敗しました。ページを再読み込みして確認してください。'
  }
}

/**
 * カードの詳細モーダル。タイトル、詳細内容、期限、優先度、ステータス(列)を編集して保存する。
 * 保存と「完了にする」は、どちらも PUT /api/cards/{id} で5項目を送る(API_DESIGN.md の「10.2」)。
 * 「完了にする」は、画面に入力されている内容で、ステータスを「完了」にして保存する。
 * - 成功: 一覧を再取得し、成功したらモーダルを閉じる。再取得に失敗したら、モーダルを開いたまま警告を表示する
 *   (入力欄と保存は操作できなくなり、「閉じる」だけ操作できる。保存の失敗(赤)とは区別する)。
 * - 失敗(400、404、未確認): 入力を残し、通知を表示する。もう一度保存できる。自動では再送しない。
 * 「削除」は、確認のあと DELETE /api/cards/{id} を呼ぶ(API_DESIGN.md の「11」)。
 * 保存中と削除中は、互いの操作と、閉じる操作(Esc を含む)を止める。
 * 入力の最終的な検証は backend が行う。ここでの空欄チェックは、無駄な通信を避けるためのもの。
 */
export default function CardDetailDialog({ card, onChanged, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const [title, setTitle] = useState(card.title)
  const [description, setDescription] = useState(card.description)
  const [dueDate, setDueDate] = useState(card.dueDate ?? '')
  const [priority, setPriority] = useState<Priority>(card.priority)
  const [listId, setListId] = useState<ListId>(card.listId)
  const [titleError, setTitleError] = useState<string | null>(null)
  const [notice, setNotice] = useState<Notice | null>(null)
  const [saving, setSaving] = useState(false)
  const [deleting, setDeleting] = useState(false)
  // state の更新は次の描画まで反映されないため、連打は ref でも同期的に止める(保存と削除で共用する)
  const savingRef = useRef(false)
  // 保存または削除が済んでいる(一覧の再取得だけに失敗した)状態。入力、保存、削除を止める
  const saved = notice?.kind === 'reloadFailed' || notice?.kind === 'deletedReloadFailed'
  const busy = saving || deleting
  const locked = busy || saved

  // モーダルとして開く(背景を操作できなくし、フォーカスを閉じ込め、Esc で閉じられる)
  useEffect(() => {
    const dialog = dialogRef.current
    if (dialog !== null && !dialog.open) dialog.showModal()
  }, [])

  // 処理中は、Esc のキー入力も止める(onCancel だけでは、Esc を続けて押すと閉じるブラウザがあるため)
  useEffect(() => {
    if (!busy) return
    const blockEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') event.preventDefault()
    }
    document.addEventListener('keydown', blockEscape)
    return () => document.removeEventListener('keydown', blockEscape)
  }, [busy])

  async function remove() {
    if (savingRef.current || saved) return
    if (!window.confirm(`「${card.title}」を削除しますか?\n削除すると元に戻せません。`)) return

    savingRef.current = true
    setDeleting(true)
    setNotice(null)
    setTitleError(null)
    try {
      try {
        await deleteCard(card.id)
      } catch (error) {
        const notFound = classifyUpdateError(error).kind === 'notFound'
        setNotice({ kind: notFound ? 'notFound' : 'deleteFailed' })
        return
      }
      if ((await onChanged()) === 'failed') {
        setNotice({ kind: 'deletedReloadFailed' })
      } else {
        onClose()
      }
    } finally {
      savingRef.current = false
      setDeleting(false)
    }
  }

  async function save(targetListId: ListId) {
    if (savingRef.current || saved) return
    setNotice(null)
    // 空文字、半角・全角スペースだけのタイトルは送信しない(trim は全角スペースも取り除く)
    if (title.trim() === '') {
      setTitleError('タイトルを入力してください。')
      return
    }
    setTitleError(null)

    savingRef.current = true
    setSaving(true)
    try {
      try {
        // title は加工せずに送る(前後の空白の除去などは backend が行う)。期限が空なら null(期限なし)
        await updateCard(card.id, {
          title,
          description,
          dueDate: dueDate === '' ? null : dueDate,
          priority,
          listId: targetListId,
        })
      } catch (error) {
        const outcome = classifyUpdateError(error)
        setNotice({ kind: outcome.kind })
        return
      }
      // 保存に成功した。ステータスの選択も、保存した値にそろえる
      setListId(targetListId)
      const reload = await onChanged()
      if (reload === 'failed') {
        setNotice({ kind: 'reloadFailed' })
      } else {
        onClose()
      }
    } finally {
      savingRef.current = false
      setSaving(false)
    }
  }

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault() // ページの再読み込みや遷移を防ぐ
    void save(listId)
  }

  const fieldClass = 'w-full rounded border border-slate-300 bg-white px-2 py-1 disabled:bg-slate-100'
  const labelClass = 'mb-1 block text-sm text-slate-600'

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby="card-detail-title"
      // 保存中と削除中は、Esc で閉じない
      onCancel={(event) => {
        if (busy) event.preventDefault()
      }}
      onClose={onClose}
      className="m-auto w-full max-w-md rounded-lg p-0 text-slate-800 backdrop:bg-black/40"
    >
      <form onSubmit={handleSubmit} className="flex flex-col gap-3 p-5">
        <h2 id="card-detail-title" className="text-lg font-bold">
          カードの詳細
        </h2>
        <div>
          <label htmlFor="detail-title" className={labelClass}>
            タイトル
          </label>
          <input
            id="detail-title"
            type="text"
            value={title}
            onChange={(event) => {
              setTitle(event.target.value)
              setTitleError(null)
            }}
            disabled={locked}
            aria-invalid={titleError !== null}
            aria-describedby={titleError !== null ? 'detail-title-error' : undefined}
            className={fieldClass}
          />
          {titleError !== null && (
            <p id="detail-title-error" role="alert" className="mt-1 text-sm text-red-600">
              {titleError}
            </p>
          )}
        </div>
        <div>
          <label htmlFor="detail-description" className={labelClass}>
            詳細内容
          </label>
          <textarea
            id="detail-description"
            rows={4}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            disabled={locked}
            className={fieldClass}
          />
        </div>
        <div>
          <label htmlFor="detail-due-date" className={labelClass}>
            期限(任意)
          </label>
          <input
            id="detail-due-date"
            type="date"
            value={dueDate}
            onChange={(event) => setDueDate(event.target.value)}
            disabled={locked}
            className={fieldClass}
          />
        </div>
        <div className="flex gap-3">
          <div className="flex-1">
            <label htmlFor="detail-priority" className={labelClass}>
              優先度
            </label>
            <select
              id="detail-priority"
              value={priority}
              onChange={(event) => setPriority(event.target.value as Priority)}
              disabled={locked}
              className={fieldClass}
            >
              {PRIORITIES.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.label}
                </option>
              ))}
            </select>
          </div>
          <div className="flex-1">
            <label htmlFor="detail-list" className={labelClass}>
              ステータス
            </label>
            <select
              id="detail-list"
              value={listId}
              onChange={(event) => setListId(event.target.value as ListId)}
              disabled={locked}
              className={fieldClass}
            >
              {LISTS.map((list) => (
                <option key={list.id} value={list.id}>
                  {list.label}
                </option>
              ))}
            </select>
          </div>
        </div>
        {notice !== null && (
          <p
            role="alert"
            className={`text-sm ${saved ? 'text-amber-700' : 'text-red-600'}`}
          >
            {toNoticeMessage(notice)}
          </p>
        )}
        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={() => void remove()}
            disabled={locked}
            className="mr-auto rounded bg-red-600 px-3 py-1 text-white hover:bg-red-700 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {deleting ? '削除中...' : '削除'}
          </button>
          <button
            type="button"
            onClick={() => void save('done')}
            disabled={locked || card.listId === 'done'}
            className="rounded border border-slate-300 px-3 py-1 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-50"
          >
            完了にする
          </button>
          <button
            type="submit"
            disabled={locked}
            className="rounded bg-slate-700 px-3 py-1 text-white hover:bg-slate-600 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {saving ? '保存中...' : '保存'}
          </button>
          <button
            type="button"
            onClick={onClose}
            disabled={busy}
            className="rounded border border-slate-300 px-3 py-1 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-50"
          >
            閉じる
          </button>
        </div>
      </form>
    </dialog>
  )
}
