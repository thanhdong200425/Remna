import { Controller, Get, HttpStatus, Res } from '@nestjs/common';
import {
  ApiOkResponse,
  ApiProduces,
  ApiServiceUnavailableResponse,
  ApiTags,
} from '@nestjs/swagger';
import type { Response } from 'express';
import { HealthService } from './health.service';

@ApiTags('health')
@ApiProduces('text/plain')
@Controller('health')
export class HealthController {
  constructor(private readonly healthService: HealthService) {}

  @Get('live')
  @ApiOkResponse({ description: 'The API process is running', type: String })
  live(@Res() response: Response): void {
    response.status(HttpStatus.OK).type('text/plain').send('OK');
  }

  @Get('ready')
  @ApiOkResponse({ description: 'PostgreSQL is reachable', type: String })
  @ApiServiceUnavailableResponse({
    description: 'PostgreSQL is not reachable',
    type: String,
  })
  async ready(@Res() response: Response): Promise<void> {
    const ready = await this.healthService.isDatabaseReady();

    response
      .status(ready ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
      .type('text/plain')
      .send(ready ? 'READY' : 'NOT_READY');
  }
}
