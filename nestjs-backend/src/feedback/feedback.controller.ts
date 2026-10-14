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
import { FeedbackService } from './feedback.service';

/** The Help & feedback form of the app. */
@ApiTags('feedback')
@ApiBearerAuth()
@Controller('feedback')
@UseGuards(AccessTokenGuard)
@UseFilters(AuthExceptionFilter)
export class FeedbackController {
  constructor(private readonly feedback: FeedbackService) {}

  @Post()
  @HttpCode(HttpStatus.NO_CONTENT)
  async send(
    @CurrentAuth() auth: AccessTokenClaims,
    @Body() body: unknown,
  ): Promise<void> {
    await this.feedback.send(auth.userId, body);
  }
}
