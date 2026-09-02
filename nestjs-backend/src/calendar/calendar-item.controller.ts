import {
  Controller,
  Delete,
  Get,
  Header,
  Headers,
  HttpCode,
  HttpStatus,
  Param,
  Res,
  UseGuards,
} from '@nestjs/common';
import type { Response } from 'express';
import { CalendarAnalysisService } from './calendar-analysis.service';
import { LocalProductApiGuard } from './local-product-api.guard';

@Controller('calendar-items')
@UseGuards(LocalProductApiGuard)
export class CalendarItemController {
  constructor(private readonly service: CalendarAnalysisService) {}

  @Get()
  list(): Promise<unknown[]> {
    return this.service.listItems();
  }

  @Get(':id')
  get(@Param('id') id: string): Promise<unknown> {
    return this.service.getItem(id);
  }

  @Get(':id/screenshot')
  @Header('Cache-Control', 'private, no-store')
  async screenshot(
    @Param('id') id: string,
    @Headers('x-remna-screenshot-token') token: string | undefined,
    @Res() response: Response,
  ): Promise<void> {
    const screenshot = await this.service.getScreenshot(id, token);
    response.type(screenshot.mimeType).send(screenshot.bytes);
  }

  @Delete(':id')
  @HttpCode(HttpStatus.NO_CONTENT)
  delete(@Param('id') id: string): Promise<void> {
    return this.service.deleteItem(id);
  }
}
