import {
  type CanActivate,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';

@Injectable()
export class LocalProductApiGuard implements CanActivate {
  constructor(private readonly config: ConfigService) {}

  canActivate(): boolean {
    if (
      this.config.get<boolean>('ENABLE_UNAUTHENTICATED_PRODUCT_API') === true
    ) {
      return true;
    }

    throw new NotFoundException();
  }
}
