import {
  type ArgumentsHost,
  Catch,
  type ExceptionFilter,
  HttpException,
  HttpStatus,
} from '@nestjs/common';
import type { Response } from 'express';

/** Same envelope as the product API, plus an optional `Retry-After` header. */
export class AuthApiException extends HttpException {
  constructor(
    status: HttpStatus,
    readonly code: string,
    message: string,
    readonly details: {
      fieldErrors?: Record<string, string>;
      retryAfterSeconds?: number;
    } = {},
  ) {
    super(
      {
        code,
        message,
        ...(details.fieldErrors ? { fieldErrors: details.fieldErrors } : {}),
      },
      status,
    );
  }
}

@Catch(AuthApiException)
export class AuthExceptionFilter implements ExceptionFilter {
  catch(exception: AuthApiException, host: ArgumentsHost): void {
    const response = host.switchToHttp().getResponse<Response>();
    const retryAfter = exception.details.retryAfterSeconds;
    if (retryAfter !== undefined) {
      response.setHeader('Retry-After', String(retryAfter));
    }
    response.status(exception.getStatus()).json(exception.getResponse());
  }
}

export const authErrors = {
  invalidRequest: (fieldErrors: Record<string, string>) =>
    new AuthApiException(
      HttpStatus.BAD_REQUEST,
      'INVALID_AUTH_REQUEST',
      'The request is invalid.',
      { fieldErrors },
    ),
  weakPassword: (field: string, message: string) =>
    new AuthApiException(
      HttpStatus.BAD_REQUEST,
      'WEAK_PASSWORD',
      'Choose a different password.',
      { fieldErrors: { [field]: message } },
    ),
  invalidCode: () =>
    new AuthApiException(
      HttpStatus.BAD_REQUEST,
      'INVALID_CODE',
      'The code is wrong or expired. Request a new code.',
    ),
  invalidCredentials: () =>
    new AuthApiException(
      HttpStatus.UNAUTHORIZED,
      'INVALID_CREDENTIALS',
      'The email or password is incorrect.',
    ),
  googleTokenInvalid: () =>
    new AuthApiException(
      HttpStatus.UNAUTHORIZED,
      'GOOGLE_TOKEN_INVALID',
      'Google sign-in failed. Try again.',
    ),
  unauthenticated: () =>
    new AuthApiException(
      HttpStatus.UNAUTHORIZED,
      'UNAUTHENTICATED',
      'Log in to continue.',
    ),
  invalidRefreshToken: () =>
    new AuthApiException(
      HttpStatus.UNAUTHORIZED,
      'INVALID_REFRESH_TOKEN',
      'Your session has ended. Log in again.',
    ),
  emailTaken: () =>
    new AuthApiException(
      HttpStatus.CONFLICT,
      'EMAIL_TAKEN',
      'An account with this email already exists.',
    ),
  rateLimited: (retryAfterSeconds: number) =>
    new AuthApiException(
      HttpStatus.TOO_MANY_REQUESTS,
      'RATE_LIMITED',
      'Too many attempts. Try again later.',
      { retryAfterSeconds },
    ),
  emailLimitReached: (retryAfterSeconds: number) =>
    new AuthApiException(
      HttpStatus.SERVICE_UNAVAILABLE,
      'EMAIL_LIMIT_REACHED',
      "We can't send emails right now. Try again later.",
      { retryAfterSeconds },
    ),
  authUnavailable: () =>
    new AuthApiException(
      HttpStatus.SERVICE_UNAVAILABLE,
      'AUTH_UNAVAILABLE',
      'Sign-in is not available right now. Try again later.',
    ),
};
