import { HttpException, type HttpStatus } from '@nestjs/common';

export class CalendarApiException extends HttpException {
  constructor(
    status: HttpStatus,
    code: string,
    message: string,
    fieldErrors?: Record<string, string>,
  ) {
    super(
      {
        code,
        message,
        ...(fieldErrors ? { fieldErrors } : {}),
      },
      status,
    );
  }
}
