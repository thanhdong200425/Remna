import { Module } from '@nestjs/common';
import { AuthModule } from '../auth/auth.module';
import { UsageModule } from '../usage/usage.module';
import { BillingController } from './billing.controller';
import { GooglePlayDeveloperApi, PlayDeveloperApi } from './play-developer-api';
import { PlayNotificationsService } from './play-notifications.service';
import { PlayRecheckService } from './play-recheck.service';
import { PlaySubscriptionRepository } from './play-subscription.repository';
import { PlaySubscriptionService } from './play-subscription.service';

@Module({
  // AuthModule: the controller uses AccessTokenGuard.
  imports: [AuthModule, UsageModule],
  controllers: [BillingController],
  providers: [
    PlaySubscriptionService,
    PlaySubscriptionRepository,
    PlayNotificationsService,
    PlayRecheckService,
    { provide: PlayDeveloperApi, useClass: GooglePlayDeveloperApi },
  ],
})
export class BillingModule {}
