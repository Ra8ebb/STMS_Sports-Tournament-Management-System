import { useState } from 'react';
import { ApiError } from '../api/client';
import { useFeedback } from '../components/Feedback';

/**
 * Runs a mutating API call with busy state, a success toast and an error toast carrying the
 * backend's message. Field errors are returned so forms can show them next to the inputs.
 */
export function useAction() {
  const feedback = useFeedback();
  const [busy, setBusy] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  async function run<T>(key: string, fn: () => Promise<T>, successText?: string | ((r: T) => string)): Promise<{ ok: boolean; data?: T }> {
    setBusy(key);
    setFieldErrors({});
    try {
      const result = await fn();
      if (successText) feedback.success(typeof successText === 'function' ? successText(result) : successText);
      return { ok: true, data: result };
    } catch (e) {
      const err = e instanceof ApiError ? e : new ApiError(0, 'Unexpected error.');
      setFieldErrors(err.fieldErrors ?? {});
      feedback.error(err.message);
      return { ok: false };
    } finally {
      setBusy(null);
    }
  }

  return { run, busy, fieldErrors, setFieldErrors };
}
