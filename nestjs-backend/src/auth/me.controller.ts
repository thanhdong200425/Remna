import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  HttpStatus,
  Patch,
  UseFilters,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { AccessTokenGuard, CurrentAuth } from './access-token.guard';
import { AuthExceptionFilter } from './auth-api.exception';
import type { AccessTokenClaims } from './auth-tokens.service';
import { AuthService } from './auth.service';
import type { AuthUserResponse } from './auth.schemas';

@ApiTags('me')
@ApiBearerAuth()
@Controller('me')
@UseGuards(AccessTokenGuard)
@UseFilters(AuthExceptionFilter)
export class MeController {
  constructor(private readonly auth: AuthService) {}

  @Get()
  get(@CurrentAuth() auth: AccessTokenClaims): Promise<AuthUserResponse> {
    return this.auth.getAccount(auth.userId);
  }

  /** Body `{ displayName }`. `null` removes the name. */
  @Patch()
  update(
    @CurrentAuth() auth: AccessTokenClaims,
    @Body() body: unknown,
  ): Promise<AuthUserResponse> {
    return this.auth.updateProfile(auth.userId, body);
  }

  /** Google Play requires in-app account deletion. The app confirms first. */
  @Delete()
  @HttpCode(HttpStatus.NO_CONTENT)
  async delete(@CurrentAuth() auth: AccessTokenClaims): Promise<void> {
    await this.auth.deleteAccount(auth.userId);
  }
}
