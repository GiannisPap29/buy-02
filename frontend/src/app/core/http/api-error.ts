import { HttpErrorResponse } from '@angular/common/http';

// The body of every backend error (ADR-023); details holds one message per invalid field.
export interface ApiErrorBody {
  code: string;
  message: string;
  details: Record<string, string>;
}

export interface ApiError {
  status: number;
  message: string;
  fieldErrors: Record<string, string>;
}

// Turns any HTTP failure into one shape the pages can show. `messages` overrides the text per status code.
export function toApiError(
  error: unknown,
  messages: Partial<Record<number, string>> = {},
): ApiError {
  if (!(error instanceof HttpErrorResponse)) {
    return { status: 0, message: 'Something went wrong. Please try again.', fieldErrors: {} };
  }

  const body = (error.error ?? {}) as Partial<ApiErrorBody>;
  const status = error.status;
  const fallback =
    status === 0
      ? 'The server cannot be reached. Check your connection and try again.'
      : status === 429
        ? 'Too many attempts. Please wait a minute and try again.'
        : status >= 500
          ? 'The service is temporarily unavailable. Please try again soon.'
          : (body.message ?? 'Something went wrong. Please try again.');

  return {
    status,
    message: messages[status] ?? fallback,
    fieldErrors: body.details ?? {},
  };
}
