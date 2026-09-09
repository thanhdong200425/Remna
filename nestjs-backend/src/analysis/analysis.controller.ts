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
  UseGuards,
  UseInterceptors,
} from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { ApiBody, ApiConsumes, ApiHeader, ApiTags } from '@nestjs/swagger';
import { AnalysisApiException } from './analysis-api.exception';
import { AnalysisService } from './analysis.service';
import { AnalyzeScreenshotDto } from './analyze-screenshot.dto';
import { LocalProductApiGuard } from './local-product-api.guard';

type UploadedScreenshot = {
  buffer?: Buffer;
  mimetype?: string;
  size?: number;
};

@ApiTags('analyses')
@Controller('analyses')
@UseGuards(LocalProductApiGuard)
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
    @UploadedFile() file: UploadedScreenshot | undefined,
    @Headers('idempotency-key') idempotencyKey: string | undefined,
    @Body('context') rawContext: string | undefined,
  ): Promise<unknown> {
    return this.service.analyze({
      file: file ?? {},
      idempotencyKey,
      context: this.parseContext(rawContext),
    });
  }

  /** Calendar only. Freezes validated values before the Android event is written. */
  @Post(':id/reservation')
  reserve(@Param('id') id: string, @Body() body: unknown): Promise<unknown> {
    return this.service.reserve(id, body);
  }

  /** Vocabulary only. The typed-word fallback; tapping a listed candidate is client-side. */
  @Post(':id/selection')
  selectTerm(@Param('id') id: string, @Body() body: unknown): Promise<unknown> {
    return this.service.selectTerm(id, body);
  }

  @Post(':id/finalize')
  finalize(@Param('id') id: string, @Body() body: unknown): Promise<unknown> {
    return this.service.finalize(id, body);
  }

  @Delete(':id')
  @HttpCode(HttpStatus.NO_CONTENT)
  cancel(@Param('id') id: string): Promise<void> {
    return this.service.cancel(id);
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
