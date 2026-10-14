import {
  Body,
  Controller,
  HttpCode,
  HttpStatus,
  Post,
  UseFilters,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { AccessTokenGuard, CurrentAuth } from '../auth/access-token.guard';
import { AuthExceptionFilter } from '../auth/auth-api.exception';
import type { AccessTokenClaims } from '../auth/auth-tokens.service';
import {
  PlaySubscriptionService,
  type PlanResponse,
} from './play-subscription.service';

/** The user of a purchase is the user of the access token, never a field of the body. */
@ApiTags('billing')
@ApiBearerAuth()
@Controller('billing/google')
@UseGuards(AccessTokenGuard)
@UseFilters(AuthExceptionFilter)
export class BillingController {
  constructor(private readonly subscriptions: PlaySubscriptionService) {}

  /** Body `{ purchaseToken }`. The same token can be sent again. */
  @Post('purchases')
  @HttpCode(HttpStatus.OK)
  register(
    @CurrentAuth() auth: AccessTokenClaims,
    @Body() body: unknown,
  ): Promise<PlanResponse> {
    return this.subscriptions.register(auth.userId, body);
  }
}
