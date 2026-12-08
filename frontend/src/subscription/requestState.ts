import { useEffect, useState } from 'react'
import { errorFrom } from '../api'
import type { ApiError } from '../api'

type Resource<T> =
  | { status: 'loading' }
  | { status: 'error'; error: ApiError }
  | { status: 'ready'; value: T }

export function useResource<T>(load: (signal: AbortSignal) => Promise<T>) {
  const [state, setState] = useState<Resource<T>>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    void load(controller.signal)
      .then(value => {
        if (!controller.signal.aborted) setState({ status: 'ready', value })
      })
      .catch(error => {
        if (!controller.signal.aborted) setState({ status: 'error', error: errorFrom(error) })
      })
    return () => controller.abort()
  }, [load, attempt])

  function retry() {
    setState({ status: 'loading' })
    setAttempt(value => value + 1)
  }

  return { state, retry }
}

type Submission =
  | { status: 'idle' | 'submitting' | 'success' }
  | { status: 'error'; error: ApiError }

export function useSubmission() {
  const [state, setState] = useState<Submission>({ status: 'idle' })
  const busy = state.status === 'submitting'

  async function submit(request: () => Promise<void>) {
    if (busy) return
    setState({ status: 'submitting' })
    try {
      await request()
      setState({ status: 'success' })
    } catch (error) {
      setState({ status: 'error', error: errorFrom(error) })
    }
  }

  return {
    busy,
    succeeded: state.status === 'success',
    error: state.status === 'error' ? state.error : undefined,
    submit,
    reset: () => setState({ status: 'idle' }),
  }
}
