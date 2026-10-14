import {
  Body,
  Controller,
  HttpCode,
  HttpStatus,
  Put,
  UseFilters,
  UseGuards,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { z } from 'zod';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { AccessTokenGuard, CurrentAuth } from '../auth/access-token.guard';
import { AuthExceptionFilter } from '../auth/auth-api.exception';
import type { AccessTokenClaims } from '../auth/auth-tokens.service';
import { ScanUsageService } from './scan-usage.service';

const devPlanSchema = z.object({ plan: z.enum(['free', 'pro']) });

/**
 * Sets the plan of the signed-in user with no purchase. For development only,
 * until the server checks Google Play purchases.
 *
 * It works only with `DEV_PLAN_SWITCH=true`. The environment check refuses
 * that value in production, so this route always answers 404 there.
 */
@ApiTags('dev')
@ApiBearerAuth()
@Controller('dev/plan')
@UseGuards(AccessTokenGuard)
@UseFilters(AuthExceptionFilter)
export class DevPlanController {
  constructor(
    private readonly usage: ScanUsageService,
    private readonly config: ConfigService,
  ) {}

  @Put()
  @HttpCode(HttpStatus.NO_CONTENT)
  async set(
    @CurrentAuth() auth: AccessTokenClaims,
    @Body() body: unknown,
  ): Promise<void> {
    if (this.config.get<boolean>('DEV_PLAN_SWITCH') !== true) {
      throw new AnalysisApiException(
        HttpStatus.NOT_FOUND,
        'NOT_FOUND',
        'Not found.',
      );
    }
    const parsed = devPlanSchema.safeParse(body);
    if (!parsed.success) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_PLAN',
        'Plan must be "free" or "pro".',
      );
    }
    await this.usage.setPlan(auth.userId, parsed.data.plan);
  }
}
