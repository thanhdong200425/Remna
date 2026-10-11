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
  UseFilters,
  UseGuards,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { Response } from 'express';
import { ImageStorageService } from '../analysis/image-storage.service';
import { AccessTokenGuard, CurrentAuth } from '../auth/access-token.guard';
import { AuthExceptionFilter } from '../auth/auth-api.exception';
import type { AccessTokenClaims } from '../auth/auth-tokens.service';
import { ItemService } from './item.service';

/** Every route reads and deletes only the items of the user in the access token. */
@ApiTags('items')
@ApiBearerAuth()
@Controller('items')
@UseGuards(AccessTokenGuard)
@UseFilters(AuthExceptionFilter)
export class ItemController {
  constructor(
    private readonly service: ItemService,
    private readonly storage: ImageStorageService,
  ) {}

  @Get()
  list(@CurrentAuth() auth: AccessTokenClaims): Promise<unknown[]> {
    return this.service.list(auth.userId);
  }

  @Get(':id')
  get(
    @CurrentAuth() auth: AccessTokenClaims,
    @Param('id') id: string,
  ): Promise<unknown> {
    return this.service.get(auth.userId, id);
  }

  @Get(':id/screenshot')
  @Header('Cache-Control', 'private, no-store')
  async screenshot(
    @CurrentAuth() auth: AccessTokenClaims,
    @Param('id') id: string,
    @Headers('x-remna-screenshot-token') token: string | undefined,
    @Res() response: Response,
  ): Promise<void> {
    const screenshot = await this.service.getScreenshot(auth.userId, id, token);
    response.type(screenshot.mimeType).send(screenshot.bytes);
  }

  @Delete(':id')
  @HttpCode(HttpStatus.NO_CONTENT)
  async delete(
    @CurrentAuth() auth: AccessTokenClaims,
    @Param('id') id: string,
  ): Promise<void> {
    const storageKey = await this.service.delete(auth.userId, id);
    if (storageKey) await this.storage.delete(storageKey);
  }
}
