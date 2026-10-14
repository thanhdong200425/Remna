import { Controller, Get, UseFilters, UseGuards } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { AccessTokenGuard, CurrentAuth } from '../auth/access-token.guard';
import { AuthExceptionFilter } from '../auth/auth-api.exception';
import type { AccessTokenClaims } from '../auth/auth-tokens.service';
import { ScanUsageService, type UsageResponse } from './scan-usage.service';

/** The plan and the scans of the user in the access token. */
@ApiTags('me')
@ApiBearerAuth()
@Controller('me/usage')
@UseGuards(AccessTokenGuard)
@UseFilters(AuthExceptionFilter)
export class UsageController {
  constructor(private readonly usage: ScanUsageService) {}

  @Get()
  get(@CurrentAuth() auth: AccessTokenClaims): Promise<UsageResponse> {
    return this.usage.usageOf(auth.userId);
  }
}
