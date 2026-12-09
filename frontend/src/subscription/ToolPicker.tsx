import { useId, useState } from 'react'
import type { Tool } from '../api'

const toolLogos = new Map([
  ['codex', '/images/tools/codex.png'],
  ['claude-code', '/images/tools/claude-code.png'],
  ['claude-platform', '/images/tools/claude-platform.png'],
  ['gemini-cli', '/images/tools/gemini-cli.png'],
  ['gemini-api', '/images/tools/gemini-api.png'], // Google AI Studio icon from the Gemini API docs.
  ['antigravity', '/images/tools/antigravity.png'],
])

export function ToolPicker({ tools, selected, onChange, disabled, error }: {
  tools: Tool[]
  selected: number[]
  onChange: (value: number[]) => void
  disabled: boolean
  error?: string
}) {
  const errorId = useId()

  function changeSelection(toolId: number, checked: boolean) {
    const nextSelection = checked ? [...selected, toolId] : selected.filter(id => id !== toolId)
    onChange(nextSelection)
  }

  return (
    <fieldset disabled={disabled} className="tool-picker" aria-describedby={error ? errorId : undefined}>
      <legend>받아볼 도구</legend>
      <div className="tool-grid">
        {tools.map(tool => {
          const logo = toolLogos.get(tool.slug)

          return (
            <label className="tool-option" key={tool.id}>
              <span className="tool-mark" aria-hidden="true">
                {logo && <img src={logo} alt="" width={28} height={28} />}
              </span>
              <span className="tool-name">{tool.displayName}</span>
              <input
                type="checkbox"
                checked={selected.includes(tool.id)}
                aria-invalid={error ? true : undefined}
                aria-describedby={error ? errorId : undefined}
                onChange={event => changeSelection(tool.id, event.target.checked)}
              />
            </label>
          )
        })}
      </div>
      {error && <p className="field-error" id={errorId} role="alert">{error}</p>}
    </fieldset>
  )
}

export function useToolSelection(initialSelection: number[] | (() => number[])) {
  const [selected, setSelected] = useState(initialSelection)
  const [invalid, setInvalid] = useState(false)

  function change(ids: number[]) {
    setSelected(ids)
    setInvalid(false)
  }

  function validate(form: HTMLFormElement) {
    if (selected.length > 0) return true

    setInvalid(true)
    form.querySelector<HTMLInputElement>('input[type="checkbox"]')?.focus()
    return false
  }

  return { selected, error: invalid ? '받아볼 도구를 한 개 이상 선택해 주세요.' : undefined, change, validate }
}
