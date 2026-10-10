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
import { ApiTags } from '@nestjs/swagger';
import type { Response } from 'express';
import { ImageStorageService } from '../analysis/image-storage.service';
import { LocalProductApiGuard } from '../analysis/local-product-api.guard';
import { ItemService } from './item.service';

@ApiTags('items')
@Controller('items')
@UseGuards(LocalProductApiGuard)
export class ItemController {
  constructor(
    private readonly service: ItemService,
    private readonly storage: ImageStorageService,
  ) {}

  @Get()
  list(): Promise<unknown[]> {
    return this.service.list();
  }

  @Get(':id')
  get(@Param('id') id: string): Promise<unknown> {
    return this.service.get(id);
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
  async delete(@Param('id') id: string): Promise<void> {
    const storageKey = await this.service.delete(id);
    if (storageKey) await this.storage.delete(storageKey);
  }
}
