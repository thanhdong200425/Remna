import {
  Body,
  Controller,
  Delete,
  Headers,
  HttpCode,
  HttpStatus,
  Param,
  Post,
  UploadedFile,
  UseFilters,
  UseGuards,
  UseInterceptors,
} from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import {
  ApiBearerAuth,
  ApiBody,
  ApiConsumes,
  ApiHeader,
  ApiTags,
} from '@nestjs/swagger';
import { AccessTokenGuard, CurrentAuth } from '../auth/access-token.guard';
import { AuthExceptionFilter } from '../auth/auth-api.exception';
import type { AccessTokenClaims } from '../auth/auth-tokens.service';
import { AnalysisApiException } from './analysis-api.exception';
import { AnalysisService } from './analysis.service';
import { AnalyzeScreenshotDto } from './analyze-screenshot.dto';

type UploadedScreenshot = {
  buffer?: Buffer;
  mimetype?: string;
  size?: number;
};

/** Every route works only on the drafts of the user in the access token. */
@ApiTags('analyses')
@ApiBearerAuth()
@Controller('analyses')
@UseGuards(AccessTokenGuard)
@UseFilters(AuthExceptionFilter)
export class AnalysisController {
  constructor(private readonly service: AnalysisService) {}

  @Post()
  @ApiConsumes('multipart/form-data')
  @ApiHeader({
    name: 'Idempotency-Key',
    required: true,
    description:
      'UUID. Reusing the same key with the same screenshot returns the existing analysis.',
    schema: {
      type: 'string',
      format: 'uuid',
      example: '550e8400-e29b-41d4-a716-446655440000',
    },
  })
  @ApiBody({ type: AnalyzeScreenshotDto })
  @UseInterceptors(
    FileInterceptor('screenshot', {
      limits: { fileSize: 10 * 1024 * 1024, files: 1 },
    }),
  )
  analyze(
    @CurrentAuth() auth: AccessTokenClaims,
    @UploadedFile() file: UploadedScreenshot | undefined,
    @Headers('idempotency-key') idempotencyKey: string | undefined,
    @Body('context') rawContext: string | undefined,
  ): Promise<unknown> {
    return this.service.analyze({
      userId: auth.userId,
      file: file ?? {},
      idempotencyKey,
      context: this.parseContext(rawContext),
    });
  }

  /** Calendar only. Freezes validated values before the Android event is written. */
  @Post(':id/reservation')
  reserve(
    @CurrentAuth() auth: AccessTokenClaims,
    @Param('id') id: string,
    @Body() body: unknown,
  ): Promise<unknown> {
    return this.service.reserve(auth.userId, id, body);
  }

  /** Vocabulary only. The typed-word fallback; tapping a listed candidate is client-side. */
  @Post(':id/selection')
  selectTerm(
    @CurrentAuth() auth: AccessTokenClaims,
    @Param('id') id: string,
    @Body() body: unknown,
  ): Promise<unknown> {
    return this.service.selectTerm(auth.userId, id, body);
  }

  /**
   * Moves the draft to another kind. The agent can run here, so this can take
   * as long as `POST /analyses`.
   */
  @Post(':id/kind')
  switchKind(
    @CurrentAuth() auth: AccessTokenClaims,
    @Param('id') id: string,
    @Body() body: unknown,
  ): Promise<unknown> {
    return this.service.switchKind(auth.userId, id, body);
  }

  @Post(':id/finalize')
  finalize(
    @CurrentAuth() auth: AccessTokenClaims,
    @Param('id') id: string,
    @Body() body: unknown,
  ): Promise<unknown> {
    return this.service.finalize(auth.userId, id, body);
  }

  @Delete(':id')
  @HttpCode(HttpStatus.NO_CONTENT)
  cancel(
    @CurrentAuth() auth: AccessTokenClaims,
    @Param('id') id: string,
  ): Promise<void> {
    return this.service.cancel(auth.userId, id);
  }

  private parseContext(value: string | undefined): unknown {
    if (!value) return undefined;
    try {
      return JSON.parse(value) as unknown;
    } catch {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_ANALYSIS_CONTEXT',
        'Analysis context must be valid JSON.',
      );
    }
  }
}
