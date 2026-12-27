import { HttpErrorResponse } from '@angular/common/http';
import { toApiError } from './api-error';

describe('toApiError', () => {
  it('reads the message and the field errors from { code, message, details }', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: {
        code: 'BAD_REQUEST',
        message: 'Validation failed',
        details: { name: 'must not be blank' },
      },
    });

    expect(toApiError(error)).toEqual({
      status: 400,
      message: 'Validation failed',
      fieldErrors: { name: 'must not be blank' },
    });
  });

  it('has no field errors when the body is not JSON', () => {
    const error = new HttpErrorResponse({ status: 502, error: '<html></html>' });

    expect(toApiError(error).fieldErrors).toEqual({});
  });
});
