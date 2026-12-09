import { useState } from 'react'
import type { FormEvent } from 'react'
import { useSubmission } from './requestState'

export function useToolSelectionForm(
  initialSelection: number[] | (() => number[]),
  save: (toolIds: number[]) => Promise<void>,
) {
  const [selected, setSelected] = useState(initialSelection)
  const [missingSelection, setMissingSelection] = useState(false)
  const submission = useSubmission()

  function changeSelection(ids: number[]) {
    setSelected(ids)
    setMissingSelection(false)
    submission.reset()
  }

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (selected.length === 0) {
      setMissingSelection(true)
      event.currentTarget.querySelector<HTMLInputElement>('input[type="checkbox"]')?.focus()
      return
    }

    void submission.submit(() => save(selected))
  }

  const serverError = submission.error?.fieldErrors.toolIds
  const validationError = missingSelection ? '받아볼 도구를 한 개 이상 선택해 주세요.' : undefined

  return {
    picker: { selected, disabled: submission.busy, error: serverError ?? validationError, onChange: changeSelection },
    onSubmit,
    submission,
  }
}
