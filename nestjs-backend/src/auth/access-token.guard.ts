import {
  type CanActivate,
  createParamDecorator,
  type ExecutionContext,
  Injectable,
} from '@nestjs/common';
import type { Request } from 'express';
import { authErrors } from './auth-api.exception';
import {
  type AccessTokenClaims,
  AuthTokensService,
} from './auth-tokens.service';

type AuthenticatedRequest = Request & { auth?: AccessTokenClaims };

/** `Authorization: Bearer <access token>`, else 401 UNAUTHENTICATED. */
@Injectable()
export class AccessTokenGuard implements CanActivate {
  constructor(private readonly tokens: AuthTokensService) {}

  canActivate(context: ExecutionContext): boolean {
    const request = context.switchToHttp().getRequest<AuthenticatedRequest>();
    const match = /^Bearer (\S+)$/.exec(request.headers.authorization ?? '');
    const claims = match ? this.tokens.verifyAccessToken(match[1]) : null;
    if (!claims) throw authErrors.unauthenticated();

    request.auth = claims;
    return true;
  }
}

/** The claims AccessTokenGuard attached to the request. */
export const CurrentAuth = createParamDecorator(
  (_: unknown, context: ExecutionContext): AccessTokenClaims => {
    const request = context.switchToHttp().getRequest<AuthenticatedRequest>();
    if (!request.auth) throw authErrors.unauthenticated();
    return request.auth;
  },
);
